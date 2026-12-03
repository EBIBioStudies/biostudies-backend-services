package uk.ac.ebi.biostd.submission.web.resources

import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import uk.ac.ebi.biostd.api.dto.SubmissionDto
import uk.ac.ebi.biostd.persistence.common.model.BasicSubmission
import uk.ac.ebi.biostd.security.integration.model.api.SecurityUser
import uk.ac.ebi.biostd.submission.converters.BioUser
import uk.ac.ebi.biostd.submission.web.handlers.SubmissionsWebHandler
import uk.ac.ebi.biostd.submission.web.model.SubmissionFilterRequest
import uk.ac.ebi.biostd.submission.web.model.asFilter

@RestController
@RequestMapping("/submissions")
class SubmissionQueryResource(
    private val submissionsWebHandler: SubmissionsWebHandler,
) {
    @GetMapping
    suspend fun getSubmissions(
        @BioUser user: SecurityUser,
        @ModelAttribute request: SubmissionFilterRequest,
    ): List<SubmissionDto> {
        val filter = request.asFilter(user.email, user.superuser, user.adminCollections)
        return submissionsWebHandler.getSubmissions(filter).map { it.asDto() }
    }

    private fun BasicSubmission.asDto() =
        SubmissionDto(
            accno = accNo,
            displayAccNo = displayAccNo,
            newSubmission = newSubmission,
            title = title.orEmpty(),
            mtime = modificationTime,
            rtime = releaseTime,
            status = status.value,
            errors = errors,
        )
}
