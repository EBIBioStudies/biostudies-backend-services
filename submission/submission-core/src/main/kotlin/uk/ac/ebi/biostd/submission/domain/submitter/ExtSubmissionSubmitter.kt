package uk.ac.ebi.biostd.submission.domain.submitter

import uk.ac.ebi.biostd.extended.model.ExtSubmission
import uk.ac.ebi.biostd.model.SubmissionId
import uk.ac.ebi.biostd.persistence.common.request.ExtSubmitRequest
import uk.ac.ebi.biostd.submission.domain.submission.SubmissionService.Companion.SYNC_SUBMIT_TIMEOUT
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

@Suppress("TooManyFunctions")
interface ExtSubmissionSubmitter {
    suspend fun createRqt(rqt: ExtSubmitRequest): SubmissionId

    suspend fun handleRequest(
        accNo: String,
        version: Int,
        waitTime: Duration = SYNC_SUBMIT_TIMEOUT.minutes,
    ): ExtSubmission

    suspend fun handleMany(
        submissions: List<SubmissionId>,
        waitTime: Duration = SYNC_SUBMIT_TIMEOUT.minutes,
    ): List<ExtSubmission>

    suspend fun handleRequestAsync(
        accNo: String,
        version: Int,
    )

    suspend fun handleManyAsync(submissions: List<SubmissionId>)
}
