package ac.uk.ebi.biostd.submission.domain.submission

import ac.uk.ebi.biostd.submission.exceptions.UserCanNotDeleteSubmission
import ac.uk.ebi.biostd.submission.exceptions.UserCanNotDeleteSubmissions
import ac.uk.ebi.biostd.submission.model.SubmitRequest
import ac.uk.ebi.biostd.submission.stats.service.SubmissionStatsService
import mu.KotlinLogging
import uk.ac.ebi.biostd.events.service.EventsPublisherService
import uk.ac.ebi.biostd.extended.model.ExtSubmission
import uk.ac.ebi.biostd.io.FileUtils.cleanDirectory
import uk.ac.ebi.biostd.model.SubmissionId
import uk.ac.ebi.biostd.paths.SubmissionFolderResolver
import uk.ac.ebi.biostd.persistence.common.service.SubmissionPersistenceQueryService
import uk.ac.ebi.biostd.persistence.common.service.SubmissionPersistenceService
import uk.ac.ebi.biostd.persistence.filesystem.api.FileStorageService
import uk.ac.ebi.biostd.security.integration.components.IUserPrivilegesService
import uk.ac.ebi.biostd.security.integration.model.api.SecurityUser
import uk.ac.ebi.biostd.util.collections.ifNotEmpty

private val logger = KotlinLogging.logger {}

@Suppress("LongParameterList")
class SubmissionService(
    private val queryService: SubmissionPersistenceQueryService,
    private val userPrivilegesService: IUserPrivilegesService,
    private val submitter: SubmissionSubmitter,
    private val eventsPublisher: EventsPublisherService,
    private val submissionPersistenceService: SubmissionPersistenceService,
    private val fileStorageService: FileStorageService,
    private val submissionStatsService: SubmissionStatsService,
    private val subFolderResolver: SubmissionFolderResolver,
) {
    suspend fun submit(rqt: SubmitRequest): ExtSubmission {
        logger.info { "${rqt.accNo} ${rqt.owner} Received sync submit request with draft key '${rqt.accNo}'" }

        val (accNo, version) = submitter.processRequestDraft(rqt)
        return submitter.handleRequest(accNo, version)
    }

    suspend fun submitAsync(rqt: SubmitRequest) {
        logger.info { "${rqt.accNo} ${rqt.owner} Received async submit request with accNo '${rqt.accNo}'" }
        val (accNo, version) = submitter.processRequestDraft(rqt)
        submitter.handleRequestAsync(accNo, version)
    }

    suspend fun submitAsync(rqt: List<SubmitRequest>) {
        val requests = rqt.map { submitter.processRequestDraft(it) }.map { SubmissionId(it.accNo, it.version) }
        submitter.handleManyAsync(requests)
    }

    suspend fun deleteSubmission(
        accNo: String,
        user: SecurityUser,
    ) {
        require(userPrivilegesService.canDelete(user.email, accNo)) {
            throw UserCanNotDeleteSubmission(user.email, accNo)
        }

        delete(accNo, user.email)
    }

    suspend fun deleteSubmissions(
        submissions: List<String>,
        user: SecurityUser,
    ) {
        submissions
            .filter { !userPrivilegesService.canDelete(user.email, it) }
            .ifNotEmpty { throw UserCanNotDeleteSubmissions(user.email, it) }

        submissions.forEach { delete(it, user.email) }
    }

    private suspend fun delete(
        accNo: String,
        user: String,
    ) {
        val sub = queryService.getExtByAccNo(accNo, includeFileListFiles = true, includeLinkListLinks = true)
        val fallbackPageTab = subFolderResolver.getFallbackPageTabPath(sub).toFile()

        submissionPersistenceService.expireSubmission(accNo)
        cleanDirectory(fallbackPageTab)
        fileStorageService.deleteSubmissionFiles(sub)
        submissionStatsService.deleteByAccNo(accNo)
        eventsPublisher.submissionsRefresh(accNo, user)
    }

    companion object {
        internal const val SYNC_SUBMIT_TIMEOUT = 5L
    }
}
