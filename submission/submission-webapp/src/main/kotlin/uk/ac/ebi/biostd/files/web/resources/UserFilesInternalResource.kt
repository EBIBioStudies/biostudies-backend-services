package uk.ac.ebi.biostd.files.web.resources

import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import uk.ac.ebi.biostd.files.service.DataMoverUserFilesService
import uk.ac.ebi.biostd.security.integration.model.api.SecurityUser
import uk.ac.ebi.biostd.submission.converters.BioUser

@RestController
@RequestMapping("/internal/files/user")
@PreAuthorize("isAuthenticated()")
class UserFilesInternalResource(
    private val dataMoverUserFilesService: DataMoverUserFilesService,
) {
    @PostMapping("/upload/cluster")
    suspend fun uploadFileThroughCluster(
        @BioUser user: SecurityUser,
        @RequestParam("filePath") filePath: String,
        @RequestParam("files") files: String,
    ): String = dataMoverUserFilesService.upload(user, files, filePath)
}
