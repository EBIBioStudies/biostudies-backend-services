package ac.uk.ebi.biostd.submission.domain.request

import mu.KotlinLogging
import uk.ac.ebi.biostd.base.orFalse
import uk.ac.ebi.biostd.common.properties.SecurityProperties
import uk.ac.ebi.biostd.model.RequestStatus
import uk.ac.ebi.biostd.model.RequestStatus.VALIDATED
import uk.ac.ebi.biostd.persistence.common.model.SubmissionRequest
import uk.ac.ebi.biostd.persistence.common.service.SubmissionPersistenceQueryService
import uk.ac.ebi.biostd.persistence.common.service.SubmissionRequestPersistenceService
import uk.ac.ebi.biostd.security.integration.components.IUserPrivilegesService

private val logger = KotlinLogging.logger {}

class SubmissionRequestValidator(
    private val userPrivilegesService: IUserPrivilegesService,
    private val queryService: SubmissionPersistenceQueryService,
    private val requestService: SubmissionRequestPersistenceService,
    private val properties: SecurityProperties,
) {
    suspend fun validateRequest(
        accNo: String,
        version: Int,
        processId: String,
    ): SubmissionRequest =
        requestService.onRequest(accNo, version, RequestStatus.INDEXED_CLEANED, processId) {
            when {
                properties.preventFileDeletion -> validateRequest(it)
                else -> it.withNewStatus(VALIDATED)
            }
        }

    private suspend fun validateRequest(rqt: SubmissionRequest): SubmissionRequest {
        val submission = rqt.process!!.submission
        val accNo = submission.accNo
        val submitter = submission.submitter
        val currentReleased = queryService.findCoreInfo(accNo)?.released.orFalse()

        if (currentReleased && rqt.hasFilesChanges && userPrivilegesService.canDeleteFiles(submitter, accNo).not()) {
            logger.error { "$accNo ${submission.owner} The user $submitter is not allowed to modify/delete files" }
            return rqt.withErrors(listOf("File deletion/modifications require admin permission."))
        }

        return rqt.withNewStatus(VALIDATED)
    }

    /**
     * A submission request has file changes if:
     * - Any file has been deleted (deprecatedFiles > 0)
     * - Any file has been replaced (conflictingFiles > 0)
     */
    private val SubmissionRequest.hasFilesChanges: Boolean
        get() = process!!.fileChanges.deprecatedFiles > 0 || process!!.fileChanges.conflictingFiles > 0
}
