package ac.uk.ebi.biostd.security.domain.service

import ac.uk.ebi.biostd.security.domain.exception.GrantPermissionException
import ac.uk.ebi.biostd.security.domain.exception.PermissionsUserDoesNotExistsException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uk.ac.ebi.biostd.persistence.common.exception.SubmissionNotFoundException
import uk.ac.ebi.biostd.persistence.common.model.AccessType
import uk.ac.ebi.biostd.persistence.common.service.SubmissionMetaQueryService
import uk.ac.ebi.biostd.persistence.model.DbAccessPermission
import uk.ac.ebi.biostd.persistence.model.DbAccessTag
import uk.ac.ebi.biostd.persistence.repositories.AccessPermissionRepository
import uk.ac.ebi.biostd.persistence.repositories.AccessTagDataRepo
import uk.ac.ebi.biostd.persistence.repositories.UserDataRepository
import uk.ac.ebi.biostd.security.integration.components.IUserPrivilegesService

class PermissionService(
    private val submissionQueryService: SubmissionMetaQueryService,
    private val permissionRepository: AccessPermissionRepository,
    private val userRepository: UserDataRepository,
    private val tagRepository: AccessTagDataRepo,
    private val userPrivilegesService: IUserPrivilegesService,
) {
    suspend fun grantPermission(
        user: String,
        accessType: AccessType,
        targetUser: String,
        accNo: String,
    ) = withContext(Dispatchers.IO) {
        require(userPrivilegesService.canGrantPermissions(user, accNo)) { throw GrantPermissionException(user, accNo) }
        require(submissionQueryService.existByAccNo(accNo)) { throw SubmissionNotFoundException(accNo) }

        val target = userRepository.findByEmail(targetUser) ?: throw PermissionsUserDoesNotExistsException(targetUser)
        val accessTag = tagRepository.findByName(accNo) ?: tagRepository.save(DbAccessTag(name = accNo))

        if (permissionRepository.permissionExists(accessType, targetUser, accNo).not()) {
            permissionRepository.save(DbAccessPermission(accessType = accessType, user = target, accessTag = accessTag))
        }
    }
}
