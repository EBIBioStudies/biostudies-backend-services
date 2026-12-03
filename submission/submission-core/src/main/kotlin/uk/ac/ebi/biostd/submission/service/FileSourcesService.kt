package uk.ac.ebi.biostd.submission.service

import uk.ac.ebi.biostd.extended.model.ExtSubmission
import uk.ac.ebi.biostd.io.builder.FilesSourceListBuilder
import uk.ac.ebi.biostd.io.sources.FileSourcesList
import uk.ac.ebi.biostd.io.sources.PreferredSource
import uk.ac.ebi.biostd.io.sources.PreferredSource.SUBMISSION
import uk.ac.ebi.biostd.io.sources.PreferredSource.USER_SPACE
import uk.ac.ebi.biostd.paths.FolderType
import uk.ac.ebi.biostd.security.integration.components.IUserPrivilegesService
import uk.ac.ebi.biostd.security.integration.model.api.SecurityUser
import java.io.File

private val DEFAULT_SOURCES = listOf(USER_SPACE, SUBMISSION)

class FileSourcesService(
    private val builder: FilesSourceListBuilder,
    private val userPrivilegesService: IUserPrivilegesService,
) {
    suspend fun submissionSources(rqt: FileSourcesRequest): FileSourcesList {
        val folderType = rqt.folderType
        val onBehalfUser = rqt.onBehalfUser
        val submitter = rqt.submitter
        val files = rqt.files
        val rootPath = rqt.rootPath
        val sub = rqt.previousVersion

        if (rqt.isMetadataUpdate && userPrivilegesService.canSkipFilesValidation(submitter.email, sub!!.accNo)) {
            return builder.buildFilesSourceList {
                addAdminMetadataFilesSource()
                addSubmissionSource(sub, folderType)
            }
        }

        val preferred = rqt.preferredSources.ifEmpty { DEFAULT_SOURCES }
        return builder.buildFilesSourceList {
            if (submitter.superuser) addDbFilesSource()
            if (files != null) addFilesListSource(files)
            preferred.forEach {
                when (it) {
                    USER_SPACE -> addUserSources(rootPath, onBehalfUser, submitter, folderType, this)
                    SUBMISSION -> if (sub != null) addSubmissionSource(sub, folderType)
                }
            }
        }
    }

    private fun addUserSources(
        rootPath: String?,
        owner: SecurityUser?,
        submitter: SecurityUser,
        folderType: FolderType,
        builder: FilesSourceListBuilder,
    ) {
        addUserSource(submitter, rootPath, folderType, builder)

        if (owner != null) {
            addUserSource(owner, rootPath, folderType, builder)
        }
    }

    private fun addUserSource(
        user: SecurityUser,
        rootPath: String?,
        folderType: FolderType,
        builder: FilesSourceListBuilder,
    ) {
        if (rootPath == null) {
            builder.addUserSource(user, "${user.email} user files", folderType)
        } else {
            builder.addUserSource(user, "${user.email} user files in /$rootPath", folderType, rootPath)
        }

        user.groupsFolders.forEach { builder.addGroupSource(it.groupName, it.path) }
    }
}

data class FileSourcesRequest(
    val folderType: FolderType,
    val onBehalfUser: SecurityUser?,
    val submitter: SecurityUser,
    val files: List<File>?,
    val rootPath: String?,
    val previousVersion: ExtSubmission?,
    val preferredSources: List<PreferredSource>,
) {
    val isMetadataUpdate: Boolean
        get() = previousVersion != null && preferredSources.size == 1 && preferredSources.first() == SUBMISSION
}
