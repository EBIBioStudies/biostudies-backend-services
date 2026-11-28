package uk.ac.ebi.biostd.itest.common

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uk.ac.ebi.biostd.io.FileUtils
import uk.ac.ebi.biostd.itest.entities.TestUser
import uk.ac.ebi.biostd.persistence.common.model.AccessType
import uk.ac.ebi.biostd.persistence.model.DbAccessPermission
import uk.ac.ebi.biostd.persistence.model.DbAccessTag
import uk.ac.ebi.biostd.persistence.model.DbSequence
import uk.ac.ebi.biostd.persistence.repositories.AccessPermissionRepository
import uk.ac.ebi.biostd.persistence.repositories.AccessTagDataRepo
import uk.ac.ebi.biostd.persistence.repositories.SequenceDataRepository
import uk.ac.ebi.biostd.persistence.repositories.UserDataRepository
import uk.ac.ebi.biostd.security.integration.components.SecurityQueryService
import uk.ac.ebi.biostd.security.integration.model.api.SecurityUser
import uk.ac.ebi.biostd.security.service.SecurityService

class SecurityTestService(
    private val securityService: SecurityService,
    private val securityQueryService: SecurityQueryService,
    private val userDataRepository: UserDataRepository,
    private val sequenceRepository: SequenceDataRepository,
    private val accessPermissionRepository: AccessPermissionRepository,
    private val accessTagDataRepo: AccessTagDataRepo,
) {
    fun addPermission(
        email: String,
        accNo: String,
        accessType: AccessType,
    ) {
        val user = userDataRepository.getByEmail(email)
        val tag = accessTagDataRepo.save(DbAccessTag(name = accNo))
        val permission = DbAccessPermission(accessType = accessType, user = user, accessTag = tag)
        accessPermissionRepository.save(permission)
    }

    fun ensureSequence(prefix: String) {
        if (sequenceRepository.existsByPrefix(prefix).not()) sequenceRepository.save(DbSequence(prefix))
    }

    fun getSecurityUser(email: String): SecurityUser = securityQueryService.getUser(email)

    suspend fun ensureUserRegistration(testUser: TestUser): Unit =
        withContext(Dispatchers.IO) {
            if (userDataRepository.existsByEmail(testUser.email).not()) registerUser(testUser)
        }

    private suspend fun registerUser(testUser: TestUser): SecurityUser {
        val user = securityService.registerUser(testUser.asRegisterRequest())
        if (testUser.superUser) {
            val dbUser = userDataRepository.getByEmail(user.email)
            dbUser.superuser = true
            userDataRepository.save(dbUser)
        }

        return user
    }

    fun cleanUserFolder(simpleUser: TestUser) {
        val user = securityQueryService.getUser(simpleUser.email)
        FileUtils.cleanDirectory(user.userFolder.path.toFile())
    }
}
