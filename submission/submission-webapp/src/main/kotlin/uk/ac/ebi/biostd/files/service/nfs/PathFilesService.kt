package uk.ac.ebi.biostd.files.service.nfs

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.springframework.web.multipart.MultipartFile
import uk.ac.ebi.biostd.api.UserFileType
import uk.ac.ebi.biostd.files.model.FilesSpec
import uk.ac.ebi.biostd.files.model.UserFile
import uk.ac.ebi.biostd.files.service.FileService
import uk.ac.ebi.biostd.files.utils.transferTo
import uk.ac.ebi.biostd.io.FileUtils
import uk.ac.ebi.biostd.io.Permissions
import uk.ac.ebi.biostd.io.RWXRWX___
import uk.ac.ebi.biostd.io.RW_RW____
import uk.ac.ebi.biostd.io.ext.listFilesOrEmpty
import uk.ac.ebi.biostd.io.ext.size
import java.io.File
import java.nio.file.Path

class PathFilesService internal constructor(
    private val basePath: File,
) : FileService {
    override suspend fun uploadFile(
        path: String,
        file: File,
    ) = withContext(Dispatchers.IO) {
        FileUtils.copyOrReplaceFile(
            source = file,
            target = uploadTarget(path, file.name).toFile(),
            permissions = Permissions(RW_RW____, RWXRWX___),
        )
    }

    override suspend fun uploadFiles(
        path: String,
        files: List<MultipartFile>,
    ) = withContext(Dispatchers.IO) {
        files.forEach { file -> transferTo(uploadTarget(path, requireNotNull(file.originalFilename)), file) }
    }

    override suspend fun getFile(
        path: String,
        fileName: String,
    ): File =
        withContext(Dispatchers.IO) {
            val userFile = basePath.safeResolve(path).safeResolve(fileName)
            userFile
        }

    override suspend fun createFolder(
        path: String,
        folderName: String,
    ) = withContext(Dispatchers.IO) {
        val folder = basePath.safeResolve(path).safeResolve(folderName)
        FileUtils.createEmptyFolder(folder.toPath(), RWXRWX___)
    }

    override suspend fun listFiles(path: String): FilesSpec =
        withContext(Dispatchers.IO) {
            val folder = basePath.safeResolve(path)

            val files =
                folder
                    .listFilesOrEmpty()
                    .map {
                        UserFile(
                            name = it.name,
                            path = it.parentFile.relativeTo(basePath).toString(),
                            fileSize = it.size(calculateDirectories = false),
                            type = UserFileType.getType(it),
                        )
                    }
            FilesSpec(files)
        }

    override suspend fun deleteFile(
        path: String,
        fileName: String,
    ) = withContext(Dispatchers.IO) {
        val userFile = basePath.safeResolve(path).safeResolve(fileName)
        FileUtils.deleteFile(userFile)
    }

    override suspend fun renameFile(
        path: String,
        originalName: String,
        newName: String,
    ) = withContext(Dispatchers.IO) {
        val sourceFile = basePath.safeResolve(path).safeResolve(originalName)
        val targetFile = basePath.safeResolve(path).safeResolve(newName)

        require(sourceFile.exists()) {
            "The file to be renamed does not exist: $sourceFile"
        }
        require(targetFile.exists().not()) {
            "The new name for the file already exists at $path, please choose a different name than $newName"
        }

        check(sourceFile.renameTo(targetFile)) {
            "Failed to rename file from '$originalName' to '$newName'"
        }
    }

    private fun uploadTarget(
        path: String,
        filename: String,
    ): Path {
        val directory = basePath.toPath().toAbsolutePath().normalize().resolveUploadPath(path)
        val target = directory.resolveUploadPath(filename)
        require(target != directory) { "Upload filename is required" }
        return target
    }

    private fun Path.resolveUploadPath(value: String): Path {
        val relative = Path.of(value)
        require(!relative.isAbsolute && relative.none { it.toString() == ".." }) {
            "Upload paths must be relative and must not contain '..' segments"
        }
        val target = resolve(relative).normalize()
        if (target.startsWith(this)) return target
        throw IllegalArgumentException("Upload path escapes the target directory")
    }

    private fun File.safeResolve(path: String): File {
        val resolved = resolve(path)
        require(resolved.startsWith(basePath)) { "The user does not have permission for accessing path '$path'" }
        return resolved
    }
}
