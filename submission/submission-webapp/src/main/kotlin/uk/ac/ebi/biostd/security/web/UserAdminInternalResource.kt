package uk.ac.ebi.biostd.security.web

import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import uk.ac.ebi.biostd.extended.model.ExtUser
import uk.ac.ebi.biostd.model.FolderStats
import uk.ac.ebi.biostd.model.MigrateHomeOptions
import uk.ac.ebi.biostd.security.domain.service.ExtUserService
import uk.ac.ebi.biostd.security.integration.components.SecurityQueryService
import uk.ac.ebi.biostd.security.service.SecurityService

@RestController
@RequestMapping("/internal/security/users")
class UserAdminInternalResource(
    private val extUserService: ExtUserService,
    private val securityService: SecurityService,
    private val securityQueryService: SecurityQueryService,
) {
    @GetMapping("/extended/{email:.*}")
    fun getExtUser(
        @PathVariable email: String,
    ): ExtUser = extUserService.getExtUser(email)

    @GetMapping("/{email:.*}/home-stats")
    fun getExtUserHomeStats(
        @PathVariable email: String,
    ): FolderStats = securityQueryService.getUserFolderStats(email)

    @PostMapping("/{email:.*}/migrate")
    suspend fun migrateUser(
        @PathVariable email: String,
        @RequestBody migrateOptions: MigrateHomeOptions,
    ) {
        securityService.updateMagicFolder(email, migrateOptions)
    }
}
