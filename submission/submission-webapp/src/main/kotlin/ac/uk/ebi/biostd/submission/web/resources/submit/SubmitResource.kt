package ac.uk.ebi.biostd.submission.web.resources.submit

import ac.uk.ebi.biostd.submission.converters.BioUser
import ac.uk.ebi.biostd.submission.web.handlers.SubmitBuilderRequest
import ac.uk.ebi.biostd.submission.web.handlers.SubmitRequestBuilder
import ac.uk.ebi.biostd.submission.web.handlers.SubmitWebHandler
import org.springframework.http.MediaType.APPLICATION_JSON_VALUE
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseBody
import org.springframework.web.bind.annotation.RestController
import uk.ac.ebi.biostd.api.OnBehalfParameters
import uk.ac.ebi.biostd.api.SubmitParameters
import uk.ac.ebi.biostd.integration.SubFormat
import uk.ac.ebi.biostd.model.SubmissionId
import uk.ac.ebi.biostd.model.constants.APPLICATION_JSON
import uk.ac.ebi.biostd.model.constants.SUBMISSION_TYPE
import uk.ac.ebi.biostd.model.constants.TEXT_PLAIN
import uk.ac.ebi.biostd.security.integration.model.api.SecurityUser

@RestController
@RequestMapping("/submissions")
@PreAuthorize("isAuthenticated()")
@Suppress("LongParameterList")
class SubmitResource(
    private val submitWebHandler: SubmitWebHandler,
    private val submitRequestBuilder: SubmitRequestBuilder,
) {
    @PostMapping(
        headers = ["$SUBMISSION_TYPE=$TEXT_PLAIN"],
        produces = [APPLICATION_JSON_VALUE],
    )
    @ResponseBody
    suspend fun submitTsv(
        @BioUser user: SecurityUser,
        onBehalfRequest: OnBehalfParameters?,
        @RequestBody submission: String,
        @ModelAttribute parameters: SubmitParameters,
    ): SubmissionId {
        val buildRequest = SubmitBuilderRequest(user, onBehalfRequest, parameters)
        val request = submitRequestBuilder.buildContentRequest(submission, SubFormat.TSV, buildRequest)
        return submitWebHandler.submit(request)
    }

    @PostMapping(
        headers = ["$SUBMISSION_TYPE=$APPLICATION_JSON"],
        produces = [APPLICATION_JSON_VALUE],
    )
    @ResponseBody
    suspend fun submitJson(
        @BioUser user: SecurityUser,
        onBehalfRequest: OnBehalfParameters?,
        @RequestBody submission: String,
        @ModelAttribute parameters: SubmitParameters,
    ): SubmissionId {
        val buildRequest = SubmitBuilderRequest(user, onBehalfRequest, parameters)
        val request = submitRequestBuilder.buildContentRequest(submission, SubFormat.JSON, buildRequest)
        return submitWebHandler.submit(request)
    }
}
