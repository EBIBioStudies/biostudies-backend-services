package uk.ac.ebi.biostd.groups.web

import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.ResponseBody
import org.springframework.web.bind.annotation.RestController
import uk.ac.ebi.biostd.api.dto.UserGroupDto
import uk.ac.ebi.biostd.model.Group
import uk.ac.ebi.biostd.persistence.model.DbUserGroup
import uk.ac.ebi.biostd.security.exception.GroupsGroupDescriptionMustNotBeNullException
import uk.ac.ebi.biostd.security.exception.GroupsGroupNameMustNotBeNullException
import uk.ac.ebi.biostd.security.exception.GroupsUserNameMustNotBeNullException
import uk.ac.ebi.biostd.security.integration.components.IGroupService
import uk.ac.ebi.biostd.security.integration.model.api.SecurityUser
import uk.ac.ebi.biostd.submission.converters.BioUser

@RestController
@PreAuthorize("isAuthenticated()")
class GroupsResource(private val groupService: IGroupService) {
    @GetMapping("/groups")
    @ResponseBody
    fun getGroups(
        @BioUser user: SecurityUser,
    ): List<Group> = user.groupsFolders.map { Group(it.groupName, it.description) }

    @PostMapping("/groups")
    @ResponseBody
    @PreAuthorize("hasAuthority('ADMIN')")
    fun createGroup(
        @RequestBody request: GroupRequest,
    ): UserGroupDto {
        requireNotNull(request.groupName) { throw GroupsGroupNameMustNotBeNullException() }
        requireNotNull(request.description) { throw GroupsGroupDescriptionMustNotBeNullException() }
        return groupService.createGroup(request.groupName, request.description).toUserGroupDto()
    }

    @PutMapping("/groups")
    @ResponseBody
    @PreAuthorize("hasAuthority('ADMIN')")
    fun addUserInGroup(
        @RequestBody request: GroupRequest,
    ) {
        requireNotNull(request.groupName) { throw GroupsGroupNameMustNotBeNullException() }
        requireNotNull(request.userName) { throw GroupsUserNameMustNotBeNullException() }
        return groupService.addUserInGroup(request.groupName, request.userName)
    }

    private fun DbUserGroup.toUserGroupDto() = UserGroupDto(name, description)
}

data class GroupRequest(
    val groupName: String?,
    val description: String?,
    val userName: String?,
)
