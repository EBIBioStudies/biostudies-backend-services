package uk.ac.ebi.biostd.submission.domain.submission

import uk.ac.ebi.biostd.persistence.common.model.BasicSubmission
import uk.ac.ebi.biostd.persistence.common.request.SubmissionListFilter
import uk.ac.ebi.biostd.persistence.common.service.SubmissionPersistenceQueryService

class SubmissionQueryService(
    private val submissionPersistenceQueryService: SubmissionPersistenceQueryService,
) {
    suspend fun getSubmissions(filter: SubmissionListFilter): List<BasicSubmission> =
        submissionPersistenceQueryService.getSubmissionsByUser(filter)
}
