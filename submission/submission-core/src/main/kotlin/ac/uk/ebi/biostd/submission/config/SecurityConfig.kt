package ac.uk.ebi.biostd.submission.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Import
import uk.ac.ebi.biostd.client.cluster.api.ClusterClient
import uk.ac.ebi.biostd.common.properties.ApplicationProperties
import uk.ac.ebi.biostd.events.service.EventsPublisherService
import uk.ac.ebi.biostd.persistence.common.service.SubmissionMetaQueryService
import uk.ac.ebi.biostd.persistence.common.service.UserPermissionsService
import uk.ac.ebi.biostd.persistence.repositories.AccessTagDataRepo
import uk.ac.ebi.biostd.persistence.repositories.TokenDataRepository
import uk.ac.ebi.biostd.persistence.repositories.UserDataRepository
import uk.ac.ebi.biostd.persistence.repositories.UserGroupDataRepository
import uk.ac.ebi.biostd.security.integration.SecurityModuleConfig
import uk.ac.ebi.biostd.security.integration.components.IGroupService
import uk.ac.ebi.biostd.security.integration.components.ISecurityService
import uk.ac.ebi.biostd.security.integration.components.IUserPrivilegesService
import uk.ac.ebi.biostd.security.integration.components.SecurityFilter
import uk.ac.ebi.biostd.security.integration.components.SecurityQueryService

@Configuration
@Import(value = [FilePersistenceConfig::class, JmsPublishingConfig::class])
@Suppress("TooManyFunctions")
class SecurityConfig(
    properties: ApplicationProperties,
) {
    private val securityProps = properties.security

    @Bean
    @SuppressWarnings("LongParameterList")
    fun securityModuleConfig(
        userDataRepository: UserDataRepository,
        queryService: SubmissionMetaQueryService,
        tokenRepository: TokenDataRepository,
        tagsRepository: AccessTagDataRepo,
        groupRepository: UserGroupDataRepository,
        userPermissionsService: UserPermissionsService,
        eventsPublisherService: EventsPublisherService,
        clusterClient: ClusterClient,
    ): SecurityModuleConfig =
        SecurityModuleConfig(
            userDataRepository,
            tokenRepository,
            tagsRepository,
            groupRepository,
            queryService,
            userPermissionsService,
            eventsPublisherService,
            securityProps,
            clusterClient,
        )

    @Bean
    fun securityService(securityConfig: SecurityModuleConfig): ISecurityService = securityConfig.securityService()

    @Bean
    fun securityQueryService(securityConfig: SecurityModuleConfig): SecurityQueryService = securityConfig.securityQueryService()

    @Bean
    fun groupService(securityConfig: SecurityModuleConfig): IGroupService = securityConfig.groupService()

    @Bean
    fun userPrivilegesService(securityConfig: SecurityModuleConfig): IUserPrivilegesService = securityConfig.userPrivilegesService()

    @Bean
    fun securityFilter(securityConfig: SecurityModuleConfig): SecurityFilter = securityConfig.securityFilter()
}
