package uk.ac.ebi.biostd.submission.web.resources.ext

import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import uk.ac.ebi.biostd.base.orFalse
import uk.ac.ebi.biostd.extended.model.ExtSubmission
import uk.ac.ebi.biostd.extended.model.StorageMode
import uk.ac.ebi.biostd.model.SubmissionId
import uk.ac.ebi.biostd.model.SubmissionTransferOptions
import uk.ac.ebi.biostd.security.integration.model.api.SecurityUser
import uk.ac.ebi.biostd.submission.converters.BioUser
import uk.ac.ebi.biostd.submission.domain.extended.ExtSubmissionQueryService
import uk.ac.ebi.biostd.submission.domain.extended.ExtSubmissionService

@RestController
@RequestMapping("/internal/submissions/extended")
@Suppress("TooManyFunctions")
class ExtSubmissionResource(
    private val extSubmissionService: ExtSubmissionService,
    private val extSubmissionQueryService: ExtSubmissionQueryService,
) {
    @GetMapping("/{accNo}")
    suspend fun getExtended(
        @PathVariable accNo: String,
        @RequestParam(name = "includeFileList", required = false) includeFileList: Boolean?,
    ): ExtSubmission = extSubmissionQueryService.getExtendedSubmission(accNo, includeFileList.orFalse())

    @PostMapping("/re-trigger/{accNo}/{version}")
    suspend fun reTriggerSubmission(
        @PathVariable accNo: String,
        @PathVariable version: Int,
    ): ExtSubmission = extSubmissionService.reTriggerSubmission(accNo, version)

    @PostMapping("/refresh/{accNo}")
    suspend fun refreshSubmission(
        @BioUser user: SecurityUser,
        @PathVariable accNo: String,
    ): SubmissionId = extSubmissionService.refreshSubmission(user.email, accNo)

    @PostMapping("/reindex/{accNo}")
    suspend fun reindexSubmission(
        @PathVariable accNo: String,
    ) = extSubmissionService.reindexSubmission(accNo)

    @PostMapping("/{accNo}/generate-doi")
    suspend fun generateDoi(
        @BioUser user: SecurityUser,
        @PathVariable accNo: String,
    ): SubmissionId = extSubmissionService.generateDoi(user.email, accNo)

    @PostMapping("/{accNo}/migrate/{target}")
    suspend fun migrateSubmission(
        @BioUser user: SecurityUser,
        @PathVariable accNo: String,
        @PathVariable target: StorageMode,
    ) = extSubmissionService.migrateSubmission(user.email, accNo, target)

    @PostMapping("/transfer")
    @PreAuthorize("isAuthenticated()")
    suspend fun transferSubmissions(
        @BioUser user: SecurityUser,
        @RequestBody options: SubmissionTransferOptions,
    ) = extSubmissionService.transferSubmissions(user.email, options)

    @PostMapping("/transfer/email-update")
    @PreAuthorize("isAuthenticated()")
    suspend fun update(
        @BioUser user: SecurityUser,
        @RequestBody options: SubmissionTransferOptions,
    ) = extSubmissionService.transferEmailUpdate(user.email, options)
}
