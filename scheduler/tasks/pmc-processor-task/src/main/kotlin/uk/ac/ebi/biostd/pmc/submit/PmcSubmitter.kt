package uk.ac.ebi.biostd.pmc.submit

import ac.uk.ebi.pmc.persistence.docs.SubmissionDocument
import ac.uk.ebi.pmc.persistence.domain.ErrorsService
import ac.uk.ebi.pmc.persistence.domain.SubmissionService
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.supervisorScope
import mu.KotlinLogging
import uk.ac.ebi.biostd.api.SubmitParameters
import uk.ac.ebi.biostd.client.integration.web.BioWebClient
import uk.ac.ebi.biostd.coroutines.chunked
import uk.ac.ebi.biostd.coroutines.concurrently
import uk.ac.ebi.biostd.extended.model.StorageMode
import uk.ac.ebi.biostd.model.SubmissionId
import uk.ac.ebi.biostd.scheduler.properties.PmcMode
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.ExperimentalTime

private val logger = KotlinLogging.logger {}
private const val CONCURRENCY = 20
private const val BATCH_SIZE = 200

@OptIn(ExperimentalTime::class)
class PmcSubmitter(
    private val bioWebClient: BioWebClient,
    private val errorService: ErrorsService,
    private val submissionService: SubmissionService,
) {
    fun submitAll(
        sourceFile: String?,
        limit: Int?,
        batchSize: Int?,
    ): Unit =
        runBlocking {
            submitSubmissions(sourceFile, limit, batchSize)
        }

    fun submitSingle(submissionId: String): Unit =
        runBlocking {
            val submission = submissionService.findById(submissionId)
            submitMany(listOf(submission), 1)
        }

    private suspend fun submitSubmissions(
        sourceFile: String?,
        limit: Int?,
        configuredBatchSize: Int?,
    ) {
        val counter = AtomicInteger(0)
        val batchSize = configuredBatchSize ?: BATCH_SIZE

        logger.info { "Started submitting submission sourceFile='$sourceFile', batchSize='$batchSize', limit='$limit'" }
        supervisorScope {
            submissionService
                .findReadyToSubmit(sourceFile, limit ?: Int.MAX_VALUE)
                .chunked(batchSize)
                .concurrently(CONCURRENCY) { submitMany(it, counter.getAndIncrement()) }
                .collect()
        }
        logger.info { "Finished submitting submission sourceFile='$sourceFile', batchSize='$batchSize', limit='$limit'" }
    }

    private suspend fun submitMany(
        sub: List<SubmissionDocument>,
        idx: Int,
    ) {
        logger.info { "Submitting ${sub.size} submissions. Batch $idx" }
        submitMany(sub)
            .fold(
                {
                    logger.info { "submitted batch $idx, accNos='${sub.joinToString { it.accNo }}'" }
                    submissionService.saveSubmittingSubmissions(sub, it)
                },
                {
                    logger.error(it) { "failed to batch $idx, accNos='${sub.joinToString { it.accNo }}'" }
                    errorService.saveErrors(sub, PmcMode.SUBMIT, it)
                },
            )
    }

    private suspend fun submitMany(submissions: List<SubmissionDocument>): Result<List<SubmissionId>> {
        suspend fun getSubFiles(sub: SubmissionDocument): List<File> =
            submissionService.getSubFiles(sub.files).map { File(it.path) }.toList()

        suspend fun submitMany(): List<SubmissionId> {
            val submissionsMap = submissions.associateBy({ it.accNo }, { it.body })
            val params = SubmitParameters(storageMode = StorageMode.NFS, silentMode = true, singleJobMode = true)
            val files = submissions.associate { it.accNo to getSubFiles(it) }

            return bioWebClient.submitMultipart(
                submissions = submissionsMap,
                parameters = params,
                format = "json",
                files = files,
            )
        }

        return runCatching { submitMany() }
    }
}
