package uk.ac.ebi.biostd.security.domain.service

import uk.ac.ebi.biostd.persistence.common.model.AccessType
import uk.ac.ebi.biostd.persistence.repositories.AccessPermissionRepository

fun AccessPermissionRepository.permissionExists(
    accessType: AccessType,
    email: String,
    accessTagName: String,
): Boolean =
    existsByUserEmailAndAccessTypeAndAccessTagName(
        email,
        accessType,
        accessTagName,
    )
