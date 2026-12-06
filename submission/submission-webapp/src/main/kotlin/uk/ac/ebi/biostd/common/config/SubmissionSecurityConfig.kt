package uk.ac.ebi.biostd.common.config

import com.fasterxml.jackson.databind.ObjectMapper
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import uk.ac.ebi.biostd.persistence.common.service.SubmissionMetaQueryService
import uk.ac.ebi.biostd.persistence.repositories.AccessPermissionRepository
import uk.ac.ebi.biostd.persistence.repositories.AccessTagDataRepo
import uk.ac.ebi.biostd.persistence.repositories.UserDataRepository
import uk.ac.ebi.biostd.security.domain.service.ExtUserService
import uk.ac.ebi.biostd.security.domain.service.PermissionService
import uk.ac.ebi.biostd.security.domain.service.RevokePermissionService
import uk.ac.ebi.biostd.security.integration.components.IUserPrivilegesService
import uk.ac.ebi.biostd.security.web.SecurityMapper
import uk.ac.ebi.biostd.security.web.exception.SecurityAccessDeniedHandler
import uk.ac.ebi.biostd.security.web.exception.SecurityAuthEntryPoint

@Configuration
class SubmissionSecurityConfig(
    private val objectMapper: ObjectMapper,
) {
    @Bean
    fun extUserService(userDataRepository: UserDataRepository): ExtUserService = ExtUserService(userDataRepository)

    @Bean
    fun permissionService(
        permissionRepository: AccessPermissionRepository,
        userDataRepository: UserDataRepository,
        accessTagDataRepository: AccessTagDataRepo,
        submissionQueryService: SubmissionMetaQueryService,
        userPrivilegesService: IUserPrivilegesService,
    ): PermissionService =
        PermissionService(
            submissionQueryService,
            permissionRepository,
            userDataRepository,
            accessTagDataRepository,
            userPrivilegesService,
        )

    @Bean
    fun revokePermissionService(
        userDataRepository: UserDataRepository,
        permissionRepository: AccessPermissionRepository,
        userPrivilegesService: IUserPrivilegesService,
    ): RevokePermissionService = RevokePermissionService(userDataRepository, permissionRepository, userPrivilegesService)

    @Bean
    fun securityMapper() = SecurityMapper()

    @Bean
    fun accessDeniedHandler(): SecurityAccessDeniedHandler = SecurityAccessDeniedHandler(objectMapper)

    @Bean
    fun securityAuthenticationHandler(): SecurityAuthEntryPoint = SecurityAuthEntryPoint(objectMapper)
}
