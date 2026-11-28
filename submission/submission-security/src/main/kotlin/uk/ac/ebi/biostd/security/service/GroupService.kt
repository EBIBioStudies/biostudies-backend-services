package uk.ac.ebi.biostd.security.service

import uk.ac.ebi.biostd.io.FileUtils
import uk.ac.ebi.biostd.io.RWXR_XR_X
import uk.ac.ebi.biostd.persistence.model.DbUserGroup
import uk.ac.ebi.biostd.persistence.model.addGroup
import uk.ac.ebi.biostd.persistence.repositories.UserDataRepository
import uk.ac.ebi.biostd.persistence.repositories.UserGroupDataRepository
import uk.ac.ebi.biostd.security.exception.GroupsGroupDoesNotExistsException
import uk.ac.ebi.biostd.security.exception.GroupsUserDoesNotExistsException
import uk.ac.ebi.biostd.security.integration.components.IGroupService
import java.nio.file.Paths
import java.util.UUID

class GroupService(
    private val groupRepository: UserGroupDataRepository,
    private val userRepository: UserDataRepository,
    private val filesDirPath: String,
) : IGroupService {
    override fun createGroup(
        groupName: String,
        description: String,
    ): DbUserGroup {
        val savedGroup = groupRepository.save(DbUserGroup(groupName, description, UUID.randomUUID().toString()))
        FileUtils.createEmptyFolder(groupMagicFolder(savedGroup), RWXR_XR_X)
        return savedGroup
    }

    override fun addUserInGroup(
        groupName: String,
        userEmail: String,
    ) {
        val group = groupRepository.findByName(groupName) ?: throw GroupsGroupDoesNotExistsException(groupName)
        val user = userRepository.findByEmail(userEmail) ?: throw GroupsUserDoesNotExistsException(userEmail)
        userRepository.save(user.addGroup(group))
    }

    private fun groupMagicFolder(it: DbUserGroup) = Paths.get("$filesDirPath/${magicPath(it.secret, it.id, "b")}")

    private fun magicPath(
        secret: String,
        id: Long,
        suffix: String,
    ) = "${secret.take(2)}/${secret.drop(2)}-$suffix$id"
}
