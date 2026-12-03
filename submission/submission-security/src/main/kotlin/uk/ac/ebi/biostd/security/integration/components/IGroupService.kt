package uk.ac.ebi.biostd.security.integration.components

import uk.ac.ebi.biostd.persistence.model.DbUserGroup

interface IGroupService {
    fun createGroup(
        groupName: String,
        description: String,
    ): DbUserGroup

    fun addUserInGroup(
        groupName: String,
        userEmail: String,
    )
}
