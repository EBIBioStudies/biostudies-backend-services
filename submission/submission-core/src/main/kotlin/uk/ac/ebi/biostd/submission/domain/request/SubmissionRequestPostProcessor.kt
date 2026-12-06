package uk.ac.ebi.biostd.submission.domain.request

import uk.ac.ebi.biostd.model.RequestStatus.POST_PROCESSED
import uk.ac.ebi.biostd.model.RequestStatus.PROCESSED
import uk.ac.ebi.biostd.persistence.common.model.SubmissionRequest
import uk.ac.ebi.biostd.persistence.common.service.SubmissionRequestPersistenceService
import uk.ac.ebi.biostd.submission.domain.postprocessing.LocalPostProcessingService

class SubmissionRequestPostProcessor(
    private val requestService: SubmissionRequestPersistenceService,
    private val postProcessorService: LocalPostProcessingService,
) {
    suspend fun postProcess(
        accNo: String,
        version: Int,
        processId: String,
    ): SubmissionRequest =
        requestService.onRequest(accNo, version, PROCESSED, processId) {
            postProcessorService.postProcess(it.accNo)
            it.withNewStatus(POST_PROCESSED)
        }
}
