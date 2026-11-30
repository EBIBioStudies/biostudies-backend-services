package uk.ac.ebi.biostd.io.builder

import mu.KotlinLogging
import uk.ac.ebi.biostd.extended.model.ExtSubmission
import uk.ac.ebi.biostd.extended.model.allInnerSubmissionFiles
import uk.ac.ebi.biostd.fire.client.integration.web.FireClient
import uk.ac.ebi.biostd.ftp.FtpClient
import uk.ac.ebi.biostd.io.sources.AdminUpdateFilesSource
import uk.ac.ebi.biostd.io.sources.DbFilesSource
import uk.ac.ebi.biostd.io.sources.FileSourcesList
import uk.ac.ebi.biostd.io.sources.FilesListSource
import uk.ac.ebi.biostd.io.sources.FilesSource
import uk.ac.ebi.biostd.io.sources.FtpSource
import uk.ac.ebi.biostd.io.sources.GroupPathSource
import uk.ac.ebi.biostd.io.sources.PathSource
import uk.ac.ebi.biostd.io.sources.SourcesList
import uk.ac.ebi.biostd.io.sources.SubmissionFilesSource
import uk.ac.ebi.biostd.io.sources.UserPathSource
import uk.ac.ebi.biostd.paths.FILES_PATH
import uk.ac.ebi.biostd.paths.FolderType
import uk.ac.ebi.biostd.paths.SubmissionFolderResolver
import uk.ac.ebi.biostd.persistence.common.service.SubmissionFilesPersistenceService
import uk.ac.ebi.biostd.security.integration.model.api.FtpUserFolder
import uk.ac.ebi.biostd.security.integration.model.api.NfsUserFolder
import uk.ac.ebi.biostd.security.integration.model.api.SecurityUser
import java.io.File
import java.nio.file.Path

private val logger = KotlinLogging.logger {}

@Suppress("LongParameterList")
class FilesSourceListBuilder(
    private val folderResolver: SubmissionFolderResolver,
    private val fireClient: FireClient,
    private val userFtpClient: FtpClient,
    private val submissionFtpClient: FtpClient,
    private val filesRepository: SubmissionFilesPersistenceService,
    private val sources: MutableList<FilesSource> = mutableListOf(),
) {
    private fun build(): FileSourcesList = SourcesList(sources.toList())

    fun buildFilesSourceList(builderAction: FilesSourceListBuilder.() -> Unit): FileSourcesList {
        this.sources.clear()
        return this.apply { builderAction() }.build()
    }

    fun addAdminMetadataFilesSource() {
        sources.add(AdminUpdateFilesSource)
    }

    fun addDbFilesSource() {
        sources.add(DbFilesSource)
    }

    fun addFilesListSource(files: List<File>) {
        sources.add(FilesListSource(files))
    }

    fun addUserSource(
        securityUser: SecurityUser,
        description: String,
        folderType: FolderType,
        rootPath: String? = null,
    ) {
        val folder = securityUser.userFolder
        if (folder is NfsUserFolder) {
            val path = if (rootPath == null) folder.path else folder.path.resolve(rootPath)
            sources.add(UserPathSource(description, path))
        }

        if (folder is FtpUserFolder) {
            val nfsPath = if (rootPath == null) folder.path else folder.path.resolve(rootPath)
            when (folderType) {
                FolderType.NFS -> {
                    logger.info { "Adding user nfs files source in $nfsPath" }
                    sources.add(UserPathSource(description, nfsPath))
                }

                FolderType.FTP -> {
                    val ftpUrl = if (rootPath == null) folder.relativePath else folder.relativePath.resolve(rootPath)
                    logger.info {
                        "Adding user ftp files source in " +
                            "nfsPath='$nfsPath' " +
                            "ftpUrl='$ftpUrl'"
                    }
                    sources.add(FtpSource(description, ftpUrl, nfsPath, userFtpClient))
                }
            }
        }
    }

    fun addGroupSource(
        groupName: String,
        sourcePath: Path,
    ) {
        sources.add(GroupPathSource(groupName, sourcePath))
    }

    fun addSubmissionSource(
        submission: ExtSubmission,
        folderType: FolderType,
    ) {
        fun submissionSource(): FilesSource =
            when (folderType) {
                FolderType.NFS -> {
                    val nfsSubPath = folderResolver.getSubmissionFolder(submission, FolderType.NFS).resolve(FILES_PATH)
                    PathSource("Previous version files [File System]", nfsSubPath)
                }

                FolderType.FTP -> {
                    val ftpUrl = folderResolver.getSubmissionFolder(submission, FolderType.FTP).resolve(FILES_PATH)
                    val nfsPath = folderResolver.getSubmissionFolder(submission, FolderType.NFS).resolve(FILES_PATH)

                    logger.info {
                        "Adding submission ftp files source in " +
                            "nfsPath='$nfsPath' " +
                            "ftpUrl='$ftpUrl'"
                    }

                    FtpSource("Previous version files [FTP]", ftpUrl = ftpUrl, nfsPath = nfsPath, submissionFtpClient)
                }
            }

        val submissionSource = submissionSource()
        val previousVersionFiles =
            submission
                .allInnerSubmissionFiles
                .groupBy { it.filePath }
                .mapValues { it.value.first() }
        sources.add(
            SubmissionFilesSource(
                sub = submission,
                fileSource = submissionSource,
                fireClient = fireClient,
                previousVersionFiles = previousVersionFiles,
                filesRepository = filesRepository,
            ),
        )
    }
}
