package uk.ac.ebi.biostd.persistence.integration.services

import uk.ac.ebi.biostd.persistence.common.model.AccessType
import uk.ac.ebi.biostd.persistence.common.model.AccessType.ADMIN
import uk.ac.ebi.biostd.persistence.common.service.UserPermissionsService
import uk.ac.ebi.biostd.persistence.model.DbAccessPermission
import uk.ac.ebi.biostd.persistence.repositories.AccessPermissionRepository

const val DEFAULT_USER = "default_user@ebi.ac.uk"

internal class UserSqlPermissionsService(
    private val permissionRepo: AccessPermissionRepository,
) : UserPermissionsService {
    override fun allowedTags(
        user: String,
        accessType: AccessType,
    ): List<DbAccessPermission> =
        permissionRepo.findAllByUserEmailAndAccessType(user, accessType) +
            permissionRepo.findAllByUserEmailAndAccessType(user, ADMIN) +
            permissionRepo.findAllByUserEmailAndAccessType(DEFAULT_USER, accessType)

    override fun isAdmin(
        user: String,
        accessTag: String,
    ): Boolean = permissionRepo.existsByUserEmailAndAccessTypeAndAccessTagName(user, ADMIN, accessTag)

    override fun hasPermission(
        user: String,
        accessTag: String,
        accessType: AccessType,
    ): Boolean =
        permissionRepo.existsByUserEmailAndAccessTypeAndAccessTagName(user, accessType, accessTag) ||
            permissionRepo.existsByUserEmailAndAccessTypeAndAccessTagName(DEFAULT_USER, accessType, accessTag)
}
