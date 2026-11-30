package uk.ac.ebi.biostd.io.sources

import io.github.glytching.junit.extension.folder.TemporaryFolder
import io.github.glytching.junit.extension.folder.TemporaryFolderExtension
import kotlinx.coroutines.test.runTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import uk.ac.ebi.biostd.extended.model.ExtAttribute
import uk.ac.ebi.biostd.extended.model.NfsFile
import uk.ac.ebi.biostd.model.constants.FileFields.FILE_TYPE
import uk.ac.ebi.biostd.test.createFile
import java.io.File

@ExtendWith(TemporaryFolderExtension::class)
internal class PathSourceTest(
    temporaryFolder: TemporaryFolder,
) {
    private val attributes = emptyList<ExtAttribute>()
    private val file: File = temporaryFolder.createFile("abc.txt", "the content of file")

    private val testInstance = PathSource("Example description", temporaryFolder.root.toPath())

    @Test
    fun description() {
        assertThat(testInstance.description).isEqualTo("Example description")
    }

    @Test
    fun getFile() =
        runTest {
            val result = testInstance.getExtFile(file.name, FILE_TYPE.value, attributes)

            assertThat(result).isInstanceOf(NfsFile::class.java)
            assertThat((result as NfsFile).file).isEqualTo(file)
        }
}
