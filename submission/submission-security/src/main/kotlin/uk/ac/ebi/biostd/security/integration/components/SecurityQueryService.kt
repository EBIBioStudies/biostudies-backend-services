package uk.ac.ebi.biostd.security.integration.components

import uk.ac.ebi.biostd.model.FolderStats
import uk.ac.ebi.biostd.security.integration.model.api.SecurityUser
import uk.ac.ebi.biostd.security.integration.model.api.UserInfo

interface SecurityQueryService {
    fun existsByEmail(
        email: String,
        onlyActive: Boolean = true,
    ): Boolean

    fun getUser(email: String): SecurityUser

    fun getUserProfile(authToken: String): UserInfo

    fun getOrCreateInactive(
        email: String,
        username: String,
    ): SecurityUser

    fun getUserFolderStats(email: String): FolderStats
}
