package uk.ac.ebi.biostd.submission.domain.request

import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterIsInstance
import mu.KotlinLogging
import uk.ac.ebi.biostd.common.properties.ApplicationProperties
import uk.ac.ebi.biostd.errors.CircularReferenceException
import uk.ac.ebi.biostd.errors.FilesProcessingException
import uk.ac.ebi.biostd.errors.InvalidPathException
import uk.ac.ebi.biostd.exception.InvalidFileListException
import uk.ac.ebi.biostd.extended.mapping.from.ToExtSectionMapper
import uk.ac.ebi.biostd.extended.model.ExtFileType
import uk.ac.ebi.biostd.extended.model.ExtSubmission
import uk.ac.ebi.biostd.extended.model.PersistedExtFile
import uk.ac.ebi.biostd.extended.serialization.service.ExtSerializationService
import uk.ac.ebi.biostd.extended.serialization.service.filesFlow
import uk.ac.ebi.biostd.io.sources.FileSourcesList
import uk.ac.ebi.biostd.model.RequestStatus.FILES_VALIDATED
import uk.ac.ebi.biostd.model.RequestStatus.REQUESTED
import uk.ac.ebi.biostd.paths.FolderType
import uk.ac.ebi.biostd.persistence.common.model.SubmissionRequest
import uk.ac.ebi.biostd.persistence.common.service.SubmissionPersistenceQueryService
import uk.ac.ebi.biostd.persistence.common.service.SubmissionRequestPersistenceService
import uk.ac.ebi.biostd.persistence.filesystem.pagetab.PageTabService
import uk.ac.ebi.biostd.security.integration.components.SecurityQueryService
import uk.ac.ebi.biostd.submission.service.FileSourcesRequest
import uk.ac.ebi.biostd.submission.service.FileSourcesService

private val logger = KotlinLogging.logger {}

@Suppress("LongParameterList")
class SubmissionRequestFilesValidator(
    private val requestService: SubmissionRequestPersistenceService,
    private val extSerializationService: ExtSerializationService,
    private val fileSourcesService: FileSourcesService,
    private val securityService: SecurityQueryService,
    private val toExtSectionMapper: ToExtSectionMapper,
    private val queryService: SubmissionPersistenceQueryService,
    private val pageTabService: PageTabService,
    private val appProperties: ApplicationProperties,
) {
    suspend fun checkFiles(
        accNo: String,
        version: Int,
        processId: String,
    ): SubmissionRequest =
        requestService.onRequest(accNo, version, REQUESTED, processId) {
            when {
                appProperties.asyncMode -> processSafely(it)
                else -> processRequest(it)
            }
        }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun processSafely(request: SubmissionRequest): SubmissionRequest {
        try {
            return processRequest(request)
        } catch (exception: Exception) {
            logger.error(exception) { "Error processing request accNo='${request.accNo}', version=${request.version}" }
            return when (exception) {
                is FilesProcessingException -> request.withErrors(listOf(exception.message))
                is InvalidFileListException -> request.withErrors(listOf(exception.message))
                is InvalidPathException -> request.withErrors(listOf(exception.message))
                else -> request.withErrors(listOf("Unknown processing error. Please contact Admin."))
            }
        }
    }

    private suspend fun processRequest(request: SubmissionRequest): SubmissionRequest {
        val sources = sources(request)
        val sub = request.process!!.submission
        val newSection = toExtSectionMapper.convert(sub.accNo, sub.version, sub.section, sources)
        val withFiles = sub.copy(section = newSection)
        val withPageTab = pageTabService.generatePageTab(withFiles)
        validateCircularReferences(withFiles)

        return request.withNewStatus(FILES_VALIDATED, withPageTab)
    }

    private suspend fun validateCircularReferences(submission: ExtSubmission) {
        val directories = mutableSetOf<String>()
        extSerializationService
            .filesFlow(submission)
            .filterIsInstance<PersistedExtFile>()
            .filter { it.type == ExtFileType.DIR }
            .collect { directories.add(it.filePath) }

        val circularReferences = findCircularReferences(submission, directories)
        require(circularReferences.isEmpty()) { throw CircularReferenceException(circularReferences) }
    }

    private suspend fun findCircularReferences(
        submission: ExtSubmission,
        directories: Set<String>,
    ): List<Pair<String, String>> {
        val circularReferences = mutableListOf<Pair<String, String>>()
        extSerializationService
            .filesFlow(submission)
            .filterIsInstance<PersistedExtFile>()
            .collect { file ->
                var parent = file.filePath.substringBeforeLast("/", missingDelimiterValue = "")
                while (parent.isNotEmpty()) {
                    if (directories.contains(parent)) {
                        circularReferences.add(parent to file.filePath)
                        break
                    }
                    parent = parent.substringBeforeLast("/", missingDelimiterValue = "")
                }
            }

        return circularReferences
    }

    private suspend fun sources(submissionRequest: SubmissionRequest): FileSourcesList {
        val request = submissionRequest.process!!
        val submission = request.submission
        val previous = request.previousVersion?.let { queryService.getExtByAccNoAndVersion(submission.accNo, it) }
        val sourceRequest =
            FileSourcesRequest(
                folderType = FolderType.NFS,
                onBehalfUser = submissionRequest.onBehalfUser?.let { securityService.getUser(it) },
                files = submissionRequest.files,
                submitter = securityService.getUser(submission.submitter),
                rootPath = submission.rootPath,
                previousVersion = previous,
                preferredSources = submissionRequest.preferredSources,
            )

        return fileSourcesService.submissionSources(sourceRequest)
    }
}
