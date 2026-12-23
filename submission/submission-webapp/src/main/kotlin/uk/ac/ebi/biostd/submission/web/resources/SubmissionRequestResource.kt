package uk.ac.ebi.biostd.submission.web.resources

import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseBody
import org.springframework.web.bind.annotation.RestController
import uk.ac.ebi.biostd.model.RequestStatus
import uk.ac.ebi.biostd.persistence.common.service.SubmissionRequestPersistenceService

@RestController
@RequestMapping("/internal/submissions/requests")
@PreAuthorize("isAuthenticated()")
class SubmissionRequestResource(
    private val submissionRequestService: SubmissionRequestPersistenceService,
) {
    @GetMapping("/{accNo}/{version}/status")
    @ResponseBody
    suspend fun getSubmissionRequestStatus(
        @PathVariable accNo: String,
        @PathVariable version: Int,
    ): RequestStatus = submissionRequestService.getRequest(accNo, version).status

    @GetMapping("/{accNo}/{version}/errors")
    @ResponseBody
    suspend fun getSubmissionRequestErrors(
        @PathVariable accNo: String,
        @PathVariable version: Int,
    ): List<String> = submissionRequestService.getRequest(accNo, version).errors
}
