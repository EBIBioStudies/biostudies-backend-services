package uk.ac.ebi.biostd.security.service

import uk.ac.ebi.biostd.common.properties.SecurityProperties
import uk.ac.ebi.biostd.model.FolderStats
import uk.ac.ebi.biostd.persistence.model.DbUser
import uk.ac.ebi.biostd.persistence.repositories.UserDataRepository
import uk.ac.ebi.biostd.security.integration.components.SecurityQueryService
import uk.ac.ebi.biostd.security.integration.exception.UserNotFoundByEmailException
import uk.ac.ebi.biostd.security.integration.exception.UserNotFoundByTokenException
import uk.ac.ebi.biostd.security.integration.model.api.SecurityUser
import uk.ac.ebi.biostd.security.integration.model.api.UserInfo
import uk.ac.ebi.biostd.security.util.SecurityUtil
import java.time.LocalDateTime

internal class SqlSecurityQueryService(
    private val securityUtil: SecurityUtil,
    private val profileService: ProfileService,
    private val userRepository: UserDataRepository,
    private val securityProperties: SecurityProperties,
) : SecurityQueryService {
    override fun existsByEmail(
        email: String,
        onlyActive: Boolean,
    ): Boolean =
        if (onlyActive) {
            userRepository.existsByEmailAndActive(email, true)
        } else {
            userRepository.existsByEmail(email)
        }

    override fun getUser(email: String): SecurityUser =
        userRepository
            .findByEmail(email)
            ?.let { profileService.asSecurityUser(it) }
            ?: throw UserNotFoundByEmailException(email)

    override fun getUserProfile(authToken: String): UserInfo {
        val user = securityUtil.checkToken(authToken) ?: throw UserNotFoundByTokenException()
        user.lastActivity = LocalDateTime.now()
        userRepository.save(user)

        return profileService.getUserProfile(user, authToken)
    }

    override fun getUserFolderStats(email: String): FolderStats {
        val user = userRepository.findByEmail(email) ?: throw UserNotFoundByEmailException(email)
        return profileService.getUserFolderStats(user)
    }

    override fun getOrCreateInactive(
        email: String,
        username: String,
    ): SecurityUser {
        val user = userRepository.findByEmail(email) ?: createUserInactive(email, username)
        return profileService.asSecurityUser(user)
    }

    private fun createUserInactive(
        email: String,
        username: String,
    ): DbUser {
        val user =
            DbUser(
                email = email.lowercase(),
                fullName = username,
                secret = securityUtil.newKey(),
                storageMode = securityProperties.filesProperties.defaultMode,
                passwordDigest = ByteArray(0),
                notificationsEnabled = false,
            )
        user.active = false
        user.activationKey = securityUtil.newKey()
        return userRepository.save(user)
    }
}
