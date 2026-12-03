package uk.ac.ebi.biostd.security.integration

import com.fasterxml.jackson.databind.ObjectMapper
import io.jsonwebtoken.JwtParser
import io.jsonwebtoken.Jwts
import org.springframework.web.reactive.function.client.WebClient
import uk.ac.ebi.biostd.client.cluster.api.ClusterClient
import uk.ac.ebi.biostd.common.properties.SecurityProperties
import uk.ac.ebi.biostd.commons.http.JacksonFactory
import uk.ac.ebi.biostd.events.service.EventsPublisherService
import uk.ac.ebi.biostd.persistence.common.service.SubmissionMetaQueryService
import uk.ac.ebi.biostd.persistence.common.service.UserPermissionsService
import uk.ac.ebi.biostd.persistence.repositories.AccessTagDataRepo
import uk.ac.ebi.biostd.persistence.repositories.TokenDataRepository
import uk.ac.ebi.biostd.persistence.repositories.UserDataRepository
import uk.ac.ebi.biostd.persistence.repositories.UserGroupDataRepository
import uk.ac.ebi.biostd.security.integration.components.IGroupService
import uk.ac.ebi.biostd.security.integration.components.ISecurityService
import uk.ac.ebi.biostd.security.integration.components.IUserPrivilegesService
import uk.ac.ebi.biostd.security.integration.components.SecurityFilter
import uk.ac.ebi.biostd.security.integration.components.SecurityQueryService
import uk.ac.ebi.biostd.security.service.CaptchaVerifier
import uk.ac.ebi.biostd.security.service.GroupService
import uk.ac.ebi.biostd.security.service.ProfileService
import uk.ac.ebi.biostd.security.service.SecurityService
import uk.ac.ebi.biostd.security.service.SqlSecurityQueryService
import uk.ac.ebi.biostd.security.service.UserPrivilegesService
import uk.ac.ebi.biostd.security.util.SecurityUtil
import uk.ac.ebi.biostd.security.web.SpringSecurityFilter
import java.nio.file.Paths

@Suppress("LongParameterList")
class SecurityModuleConfig(
    private val userRepo: UserDataRepository,
    private val tokenRepo: TokenDataRepository,
    private val tagsDataRepository: AccessTagDataRepo,
    private val groupRepository: UserGroupDataRepository,
    private val queryService: SubmissionMetaQueryService,
    private val userPermissionsService: UserPermissionsService,
    private val eventsPublisherService: EventsPublisherService,
    private val props: SecurityProperties,
    private val clusterClient: ClusterClient,
) {
    fun securityService(): ISecurityService = securityService

    fun securityQueryService(): SecurityQueryService = securityQueryService

    fun groupService(): IGroupService = groupService

    fun securityFilter(): SecurityFilter = securityFilter

    fun userPrivilegesService(): IUserPrivilegesService = userPrivilegesService

    private val groupService by lazy { GroupService(groupRepository, userRepo, props.filesProperties.filesDirPath) }
    private val securityService by lazy {
        SecurityService(
            userRepo,
            securityUtil,
            props,
            profileService,
            captchaVerifier,
            eventsPublisherService,
            securityQueryService,
            clusterClient,
        )
    }
    private val securityQueryService by lazy {
        SqlSecurityQueryService(
            securityUtil,
            profileService,
            userRepo,
            props,
        )
    }

    private val securityFilter by lazy { SpringSecurityFilter(props.environment, securityQueryService) }
    private val userPrivilegesService by lazy {
        UserPrivilegesService(userRepo, tagsDataRepository, queryService, userPermissionsService)
    }

    private val captchaVerifier by lazy { CaptchaVerifier(WebClient.builder().build(), props) }
    private val objectMapper by lazy { JacksonFactory.createMapper() }
    private val jwtParser by lazy { Jwts.parser()!! }
    private val profileService by lazy { profileService(props, userPrivilegesService) }
    private val securityUtil by lazy { securityUtil(jwtParser, objectMapper, tokenRepo, userRepo, props) }

    companion object {
        fun securityUtil(
            jwtParser: JwtParser,
            objectMapper: ObjectMapper,
            tokenRepo: TokenDataRepository,
            userRepo: UserDataRepository,
            props: SecurityProperties,
        ): SecurityUtil = SecurityUtil(jwtParser, objectMapper, tokenRepo, userRepo, props.tokenHash, props.instanceKeys)

        fun profileService(
            props: SecurityProperties,
            userPermissionsService: IUserPrivilegesService,
        ): ProfileService =
            ProfileService(
                userFtpRootPath = props.filesProperties.userFtpRootPath,
                userFtpDirPath = Paths.get(props.filesProperties.userFtpDirPath),
                nfsUserFilesDirPath = Paths.get(props.filesProperties.filesDirPath),
                privilegesService = userPermissionsService,
            )
    }
}
