package uk.ac.ebi.biostd.files.service.nfs

import kotlinx.coroutines.test.runTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import org.springframework.mock.web.MockMultipartFile
import java.nio.file.Files
import java.nio.file.Path

internal class PathFilesServiceTest {
    @TempDir
    private lateinit var tempDir: Path

    private lateinit var root: Path
    private lateinit var outside: Path
    private lateinit var service: PathFilesService

    @BeforeEach
    fun setUp() {
        root = Files.createDirectory(tempDir.resolve("uploads"))
        outside = Files.createDirectory(tempDir.resolve("outside"))
        service = PathFilesService(root.toFile())
    }

    @Test
    fun `creates nested directories and replaces ordinary files`() =
        runTest {
            val filename = "inner folder/example.txt"
            service.uploadFiles("target", listOf(part(filename, "original")))
            service.uploadFiles("target", listOf(part(filename, "replacement")))

            assertThat(Files.readString(root.resolve("target").resolve(filename))).isEqualTo("replacement")
        }

    @Test
    fun `rejects absolute paths and parent traversal in the directory or filename`() =
        runTest {
            val invalidUploads =
                listOf(
                    outside.toString() to "example.txt",
                    "../outside" to "example.txt",
                    "target" to outside.resolve("example.txt").toString(),
                    "target" to "../example.txt",
                )

            invalidUploads.forEach { (path, filename) ->
                assertThrows<IllegalArgumentException> { service.uploadFiles(path, listOf(part(filename))) }
            }
            assertThat(root.toFile().list()).isEmpty()
            assertThat(outside.toFile().list()).isEmpty()
        }

    @Test
    fun `rejects filenames that resolve to the destination directory`() =
        runTest {
            listOf("", ".").forEach { filename ->
                assertThrows<IllegalArgumentException> { service.uploadFiles("target", listOf(part(filename))) }
            }
            assertThat(root.toFile().list()).isEmpty()
        }

    @Test
    fun `direct uploads use the same containment checks`() =
        runTest {
            val source = Files.writeString(tempDir.resolve("direct.txt"), "direct upload").toFile()

            assertThrows<IllegalArgumentException> { service.uploadFile("../outside", source) }
            service.uploadFile("target", source)

            assertThat(outside.resolve(source.name)).doesNotExist()
            assertThat(Files.readString(root.resolve("target").resolve(source.name))).isEqualTo("direct upload")
        }

    private fun part(
        filename: String,
        content: String = "uploaded",
    ) = MockMultipartFile("files", filename, null, content.toByteArray())
}
