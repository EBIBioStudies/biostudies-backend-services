package uk.ac.ebi.biostd.files.service

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uk.ac.ebi.biostd.files.exception.UserFolderNotFound
import uk.ac.ebi.biostd.files.exception.UserGroupNotFound
import uk.ac.ebi.biostd.files.service.ftp.FtpFileService
import uk.ac.ebi.biostd.files.service.nfs.PathFilesService
import uk.ac.ebi.biostd.ftp.FtpClient
import uk.ac.ebi.biostd.security.integration.model.api.FtpUserFolder
import uk.ac.ebi.biostd.security.integration.model.api.NfsUserFolder
import uk.ac.ebi.biostd.security.integration.model.api.SecurityUser
import java.io.File
import java.nio.file.Files

class FileServiceFactory(private val ftpClient: FtpClient) {
    fun forUserGroup(
        user: SecurityUser,
        groupName: String,
    ): FileService {
        return PathFilesService(getGroupPath(user, groupName))
    }

    suspend fun forUser(user: SecurityUser): FileService =
        withContext(Dispatchers.IO) {
            val folder = user.userFolder
            if (!Files.isDirectory(folder.path)) throw UserFolderNotFound()

            when (folder) {
                is FtpUserFolder -> FtpFileService(folder.relativePath, ftpClient)
                is NfsUserFolder -> PathFilesService(folder.path.toFile())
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
