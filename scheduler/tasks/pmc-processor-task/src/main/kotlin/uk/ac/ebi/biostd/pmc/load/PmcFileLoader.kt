package uk.ac.ebi.biostd.pmc.load

import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.runBlocking
import mu.KotlinLogging
import org.apache.commons.io.IOUtils
import uk.ac.ebi.biostd.base.Either
import uk.ac.ebi.biostd.base.Either.Companion.left
import uk.ac.ebi.biostd.base.Either.Companion.right
import uk.ac.ebi.biostd.functions.milisToInstant
import java.io.File
import java.io.FileInputStream
import java.io.FilenameFilter
import java.util.zip.GZIPInputStream

private val logger = KotlinLogging.logger {}

class PmcFileLoader(
    private val pmcLoader: PmcSubmissionLoader,
) {
    /**
     * List the files in the given folder and load into the system the ones not already loaded. Sequence is used so the
     * full list of file content is not loaded into memory.
     *
     * @param folder folder containing submission gzip files to be loaded into the system.
     * @param file optional file to load.
     */
    fun loadFile(
        folderPath: String?,
        filePath: String?,
    ) = runBlocking {
        logger.info { "Executing loader with loadFolder='$folderPath', loadFile='$filePath'" }

        val folder = File(requireNotNull(folderPath) { "load folder parameter is required" })
        val file = filePath?.let { folder.resolve(it) }

        val files = if (file != null) listOf(file) else folder.listFiles(GzFilter).orEmpty().toList()
        logger.info { "Started loading files. Number of files: ${files.size}" }
        processFiles(
            toProcess = files,
            processedFolder = folder.createSubFolder("processed"),
            failedFolder = folder.createSubFolder("failed"),
        )
        logger.info { "Finished loading files" }
    }

    private suspend fun processFiles(
        toProcess: List<File>,
        processedFolder: File,
        failedFolder: File,
    ): Unit =
        toProcess
            .asFlow()
            .onEach { file -> logger.info { "checking file '${file.absolutePath}'" } }
            .map { file -> runCatching { getFileData(file) }.fold({ left(it) }, { right(Pair(file, it)) }) }
            .collect { either -> processFile(either, processedFolder, failedFolder) }

    private suspend fun processFile(
        loadResult: Either<FileSpec, Pair<File, Throwable>>,
        processedFolder: File,
        failedFolder: File,
    ) {
        loadResult.fold(
            { pmcLoader.processFile(it, processedFolder) },
            { (file, error) -> pmcLoader.processCorruptedFile(file, failedFolder, error) },
        )
    }

    private fun getFileData(file: File): FileSpec {
        val entryContent = GZIPInputStream(FileInputStream(file)).use { IOUtils.toString(it, Charsets.UTF_8) }
        return FileSpec(file.absolutePath, entryContent, milisToInstant(file.lastModified()), file)
    }

    private fun File.createSubFolder(name: String): File {
        val folder = resolve(name)
        folder.mkdir()
        return folder
    }

    object GzFilter : FilenameFilter {
        override fun accept(
            dir: File,
            name: String,
        ): Boolean = name.lowercase().endsWith(".gz")
    }
}
