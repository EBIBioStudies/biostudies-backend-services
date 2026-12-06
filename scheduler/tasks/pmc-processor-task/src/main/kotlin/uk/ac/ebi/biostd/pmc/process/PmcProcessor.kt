package uk.ac.ebi.biostd.pmc.process

import ac.uk.ebi.pmc.persistence.docs.SubmissionDocument
import ac.uk.ebi.pmc.persistence.domain.ErrorsService
import ac.uk.ebi.pmc.persistence.domain.SubmissionService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import mu.KotlinLogging
import uk.ac.ebi.biostd.coroutines.concurrently
import uk.ac.ebi.biostd.integration.SerializationService
import uk.ac.ebi.biostd.integration.SubFormat
import uk.ac.ebi.biostd.model.Submission
import uk.ac.ebi.biostd.pmc.process.util.FileDownloader
import uk.ac.ebi.biostd.scheduler.properties.PmcImporterProperties
import uk.ac.ebi.biostd.scheduler.properties.PmcMode
import java.io.File
import java.nio.file.Paths

private val logger = KotlinLogging.logger {}

class PmcProcessor(
    private val serializationService: SerializationService,
    private val errorService: ErrorsService,
    private val submissionService: SubmissionService,
    private val fileDownloader: FileDownloader,
    private val properties: PmcImporterProperties,
) {
    fun processAll(sourceFile: String?): Unit = runBlocking { processSubmissions(sourceFile) }

    private suspend fun processSubmissions(sourceFile: String?) {
        logger.info { "Started processing submissions. sourceFile='$sourceFile'" }
        supervisorScope {
            submissionService
                .findReadyToProcess(sourceFile)
                .concurrently(CONCURRENCY) { processSubmission(it) }
                .collect()
        }
        logger.info { "Finished processing submissions. sourceFile='$sourceFile'" }
    }

    private suspend fun processSubmission(subDoc: SubmissionDocument) {
        logger.info { "Processing submission ${subDoc.accNo}" }
        runCatching { serializationService.deserializeSubmission(subDoc.body, SubFormat.JSON) }
            .fold(
                { sub -> downloadFiles(sub, subDoc) },
                { errorService.saveError(subDoc, PmcMode.PROCESS, it) },
            )
    }

    private suspend fun downloadFiles(
        sub: Submission,
        subDoc: SubmissionDocument,
    ) {
        val targetFolder = createTargetFolder(subDoc)
        fileDownloader.downloadFiles(targetFolder, sub).fold(
            { submissionService.saveProcessedSubmission(subDoc, it) },
            { errorService.saveError(subDoc, PmcMode.PROCESS, it) },
        )
    }

    private suspend fun createTargetFolder(subDoc: SubmissionDocument): File =
        withContext(Dispatchers.IO) {
            val target =
                Paths
                    .get(properties.temp)
                    .resolve(subDoc.accNo.takeLast(PARTITION_CHARACTERS))
                    .resolve(subDoc.accNo)
                    .resolve("${subDoc.sourceTime}")
                    .resolve("${subDoc.posInFile}")
                    .toFile()
            target.mkdirs()
            return@withContext target
        }

    companion object {
        private const val CONCURRENCY = 30
        private const val PARTITION_CHARACTERS = 3
    }
}
