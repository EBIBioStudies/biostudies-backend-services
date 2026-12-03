package uk.ac.ebi.biostd.security.domain.service

import kotlinx.coroutines.runBlocking
import org.springframework.transaction.annotation.Transactional
import uk.ac.ebi.biostd.persistence.common.model.AccessType
import uk.ac.ebi.biostd.persistence.repositories.AccessPermissionRepository
import uk.ac.ebi.biostd.persistence.repositories.UserDataRepository
import uk.ac.ebi.biostd.security.domain.exception.PermissionsUserDoesNotExistsException
import uk.ac.ebi.biostd.security.domain.exception.RevokePermissionException
import uk.ac.ebi.biostd.security.integration.components.IUserPrivilegesService

/**
 * Separate class required due to @Transactional annotation
 */
open class RevokePermissionService(
    private val userRepository: UserDataRepository,
    private val permissionRepository: AccessPermissionRepository,
    private val userPrivilegesService: IUserPrivilegesService,
) {
    @Transactional
    open fun revokePermission(
        user: String,
        accessType: AccessType,
        targetUser: String,
        accNo: String,
    ) {
        runBlocking {
            require(userPrivilegesService.canRevokePermissions(user, accNo)) {
                throw RevokePermissionException(user, accNo)
            }
        }
        require(userRepository.existsByEmail(targetUser)) { throw PermissionsUserDoesNotExistsException(targetUser) }

        if (permissionRepository.permissionExists(accessType, targetUser, accNo)) {
            permissionRepository.deleteByUserEmailAndAccessTypeAndAccessTagName(targetUser, accessType, accNo)
        }
    }
}
