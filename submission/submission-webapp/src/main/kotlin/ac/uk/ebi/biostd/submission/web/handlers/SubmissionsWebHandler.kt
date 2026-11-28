package ac.uk.ebi.biostd.submission.web.handlers

import ac.uk.ebi.biostd.submission.domain.submission.SubmissionQueryService
import ac.uk.ebi.biostd.submission.domain.submission.SubmissionService
import uk.ac.ebi.biostd.persistence.common.model.BasicSubmission
import uk.ac.ebi.biostd.persistence.common.request.SubmissionListFilter
import uk.ac.ebi.biostd.security.integration.model.api.SecurityUser

class SubmissionsWebHandler(
    private val submissionService: SubmissionService,
    private val submissionQueryService: SubmissionQueryService,
) {
    suspend fun deleteSubmission(
        accNo: String,
        user: SecurityUser,
    ): Unit = submissionService.deleteSubmission(accNo, user)

    suspend fun deleteSubmissions(
        submissions: List<String>,
        user: SecurityUser,
    ): Unit = submissionService.deleteSubmissions(submissions, user)

    suspend fun getSubmissions(filter: SubmissionListFilter): List<BasicSubmission> = submissionQueryService.getSubmissions(filter)
}
