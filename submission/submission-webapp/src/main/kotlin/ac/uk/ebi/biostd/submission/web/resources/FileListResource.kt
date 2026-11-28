package ac.uk.ebi.biostd.submission.web.resources

import ac.uk.ebi.biostd.submission.converters.BioUser
import ac.uk.ebi.biostd.submission.domain.helpers.OnBehalfUtils
import ac.uk.ebi.biostd.submission.validator.filelist.FileListValidationRequest
import ac.uk.ebi.biostd.submission.validator.filelist.FileListValidator
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import uk.ac.ebi.biostd.api.OnBehalfParameters
import uk.ac.ebi.biostd.model.constants.ACC_NO
import uk.ac.ebi.biostd.model.constants.FILE_LIST_NAME
import uk.ac.ebi.biostd.model.constants.ROOT_PATH
import uk.ac.ebi.biostd.security.integration.model.api.SecurityUser

@RestController
@RequestMapping("/submissions/fileLists")
class FileListResource(
    private val onBehalfUtils: OnBehalfUtils,
    private val fileListValidator: FileListValidator,
) {
    @PostMapping("/validate")
    suspend fun validateFileList(
        @BioUser user: SecurityUser,
        onBehalfRequest: OnBehalfParameters?,
        @RequestParam(ACC_NO) accNo: String?,
        @RequestParam(ROOT_PATH) rootPath: String?,
        @RequestParam(FILE_LIST_NAME) fileListName: String,
    ) {
        val onBehalfUser = onBehalfRequest?.let { onBehalfUtils.getOnBehalfUser(it) }
        val request = FileListValidationRequest(accNo, rootPath, fileListName, user, onBehalfUser)
        fileListValidator.validateFileList(request)
    }
}
