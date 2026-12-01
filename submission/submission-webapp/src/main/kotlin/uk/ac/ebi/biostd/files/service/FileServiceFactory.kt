package uk.ac.ebi.biostd.files.service

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uk.ac.ebi.biostd.files.exception.UserFolderNotFound
import uk.ac.ebi.biostd.files.exception.UserGroupNotFound
import uk.ac.ebi.biostd.files.service.ftp.FtpFileService
import uk.ac.ebi.biostd.files.service.nfs.PathFilesService
import uk.ac.ebi.biostd.ftp.FtpClient
import uk.ac.ebi.biostd.io.FileUtils
import uk.ac.ebi.biostd.security.integration.model.api.FtpUserFolder
import uk.ac.ebi.biostd.security.integration.model.api.NfsUserFolder
import uk.ac.ebi.biostd.security.integration.model.api.SecurityUser
import java.io.File

class FileServiceFactory(private val ftpClient: FtpClient) {
    fun forUserGroup(
        user: SecurityUser,
        groupName: String,
    ): FileService {
        return PathFilesService(getGroupPath(user, groupName))
    }

    // TODO Add proper integration test for accessibility once we have them running in the cluster
    suspend fun forUser(user: SecurityUser): FileService =
        when (val folder = user.userFolder) {
            is FtpUserFolder -> {
                require(ftpClient.directoryExists(folder.relativePath)) { throw UserFolderNotFound() }
                FtpFileService(folder.relativePath, ftpClient)
            }

            is NfsUserFolder ->
                withContext(Dispatchers.IO) {
                    val userFolder = folder.path.toFile()
                    require(FileUtils.isDirectory(userFolder)) { throw UserFolderNotFound() }
                    PathFilesService(userFolder)
                }
        }

    private fun getGroupPath(
        user: SecurityUser,
        groupName: String,
    ): File {
        val group =
            user.groupsFolders
                .find { it.groupName == groupName }
                ?: throw UserGroupNotFound(user, groupName)
        return group.path.toFile()
    }
}
