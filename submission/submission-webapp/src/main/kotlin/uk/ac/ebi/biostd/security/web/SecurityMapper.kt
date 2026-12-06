package uk.ac.ebi.biostd.security.web

import uk.ac.ebi.biostd.api.security.UserProfile
import uk.ac.ebi.biostd.model.constants.SubFields.PUBLIC_ACCESS_TAG
import uk.ac.ebi.biostd.persistence.common.model.AccessType
import uk.ac.ebi.biostd.security.integration.model.api.SecurityPermission
import uk.ac.ebi.biostd.security.integration.model.api.SecurityUser
import uk.ac.ebi.biostd.security.integration.model.api.UserInfo

class SecurityMapper {
    fun toUserProfile(userInfo: UserInfo): UserProfile =
        userInfo.let { (user, token) ->
            UserProfile(
                sessid = token,
                username = user.login,
                fullname = user.fullName,
                email = user.email,
                superuser = user.superuser,
                deny = emptyList(),
                orcid = user.orcid.orEmpty(),
                allow = getAllow(user),
                secret = user.userFolder.relativePath.toString(),
                uploadType = user.userFolder.type,
                lastActivity = user.lastActivity,
            )
        }

    private fun getAllow(user: SecurityUser): List<String> {
        val accessTags = ArrayList<String>()
        accessTags.add(user.email)
        accessTags.add(PUBLIC_ACCESS_TAG.value)
        accessTags.addAll(getPermissions(user.permissions))
        return accessTags
    }

    private fun getPermissions(permissions: Set<SecurityPermission>) =
        permissions.filter { it.accessType == AccessType.READ }.map { it.accessTag }
}
