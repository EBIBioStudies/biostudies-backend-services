package uk.ac.ebi.biostd.security.integration.model.api

import uk.ac.ebi.biostd.model.User
import uk.ac.ebi.biostd.persistence.common.model.AccessType
import java.nio.file.Path
import java.time.LocalDateTime

data class SecurityUser(
    val id: Long,
    val email: String,
    val fullName: String,
    val login: String?,
    val orcid: String?,
    val secret: String,
    val superuser: Boolean,
    val lastActivity: LocalDateTime,
    val userFolder: UserFolder,
    val groupsFolders: List<GroupFolder>,
    val permissions: Set<SecurityPermission>,
    val adminCollections: List<String>,
    val notificationsEnabled: Boolean,
) {
    fun asUser() = User(id, email, secret, fullName, notificationsEnabled)
}

data class SecurityPermission(
    val accessType: AccessType,
    val accessTag: String,
)

sealed interface UserFolder {
    val relativePath: Path
    val path: Path
    val type: String
}

data class FtpUserFolder(
    /**
     * The user ftp path. Used to access files through ftp protocol.
     */
    override val relativePath: Path,
    /**
     * The File system ftp path. Used to access ftp files as file system file.
     */
    override val path: Path,
) : UserFolder {
    override val type = "ftp"
}

data class NfsUserFolder(
    override val relativePath: Path,
    override val path: Path,
) : UserFolder {
    override val type = "nfs"
}

fun NfsUserFolder.resolve(subPath: String): Path = path.resolve(subPath)

data class GroupFolder(
    val groupName: String,
    val path: Path,
    val description: String? = null,
)
