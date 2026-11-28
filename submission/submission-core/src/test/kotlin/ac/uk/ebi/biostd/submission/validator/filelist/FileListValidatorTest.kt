package ac.uk.ebi.biostd.submission.validator.filelist

import ac.uk.ebi.biostd.submission.service.FileSourcesRequest
import ac.uk.ebi.biostd.submission.service.FileSourcesService
import io.github.glytching.junit.extension.folder.TemporaryFolder
import io.github.glytching.junit.extension.folder.TemporaryFolderExtension
import io.mockk.called
import io.mockk.clearAllMocks
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.impl.annotations.MockK
import io.mockk.junit5.MockKExtension
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import uk.ac.ebi.biostd.asserts.assertThrows
import uk.ac.ebi.biostd.common.SerializationConfig
import uk.ac.ebi.biostd.dsl.excel.excel
import uk.ac.ebi.biostd.dsl.tsv.line
import uk.ac.ebi.biostd.dsl.tsv.tsv
import uk.ac.ebi.biostd.exception.InvalidFileListException
import uk.ac.ebi.biostd.extended.model.ExtSubmission
import uk.ac.ebi.biostd.io.sources.FilesSource
import uk.ac.ebi.biostd.io.sources.SourcesList
import uk.ac.ebi.biostd.persistence.common.service.SubmissionPersistenceQueryService
import uk.ac.ebi.biostd.security.integration.model.api.SecurityUser
import uk.ac.ebi.biostd.test.createFile

@ExtendWith(MockKExtension::class, TemporaryFolderExtension::class)
class FileListValidatorTest(
    private val tempFolder: TemporaryFolder,
    @param:MockK private val source: FilesSource,
    @param:MockK private val fileSourcesService: FileSourcesService,
    @param:MockK private val submissionQueryService: SubmissionPersistenceQueryService,
) {
    private val serializationService = SerializationConfig.serializationService()
    private val filesSource = SourcesList(listOf(source))
    private val testInstance = FileListValidator(fileSourcesService, serializationService, submissionQueryService)

    @AfterEach
    fun afterEach() = clearAllMocks()

    @Test
    fun `valid file list`(
        @MockK submitter: SecurityUser,
        @MockK onBehalfUser: SecurityUser,
        @MockK extSubmission: ExtSubmission,
    ) = runTest {
        val fileSourcesSlot = slot<FileSourcesRequest>()
        val content =
            tsv {
                line("Files", "Type")
                line("ref.txt", "test")
            }
        val valid = tempFolder.createFile("valid.tsv", content.toString())

        coEvery { source.getFileList("valid.tsv") } returns valid
        coEvery { submissionQueryService.findExtByAccNo("S-BSST0") } returns extSubmission
        coEvery { fileSourcesService.submissionSources(capture(fileSourcesSlot)) } returns filesSource

        val request = FileListValidationRequest("S-BSST0", "root-path", "valid.tsv", submitter, onBehalfUser)
        testInstance.validateFileList(request)

        val fileSourceRequest = fileSourcesSlot.captured
        assertThat(fileSourceRequest.files).isNull()
        assertThat(fileSourceRequest.preferredSources).isEmpty()
        assertThat(fileSourceRequest.submitter).isEqualTo(submitter)
        assertThat(fileSourceRequest.rootPath).isEqualTo("root-path")
        assertThat(fileSourceRequest.previousVersion).isEqualTo(extSubmission)
        assertThat(fileSourceRequest.onBehalfUser).isEqualTo(onBehalfUser)

        coVerify(exactly = 1) {
            submissionQueryService.findExtByAccNo("S-BSST0")
            fileSourcesService.submissionSources(fileSourceRequest)
        }
    }

    @Test
    fun `valid file list with missing referenced files`(
        @MockK submitter: SecurityUser,
        @MockK extSubmission: ExtSubmission,
    ) = runTest {
        val fileSourcesSlot = slot<FileSourcesRequest>()
        val invalid = tempFolder.createFile("fail.xlsx")

        coEvery { source.getFileList("fail.xlsx") } returns invalid
        coEvery { submissionQueryService.findExtByAccNo("S-BSST0") } returns extSubmission
        coEvery { fileSourcesService.submissionSources(capture(fileSourcesSlot)) } returns filesSource

        excel(invalid) {
            sheet("page tab") {
                row {
                    cell("Files")
                    cell("Type")
                }
                row {
                    cell("ref.txt")
                    cell("test")
                }
                row {
                    cell("ghost.txt")
                    cell("fail")
                }
            }
        }

        val request = FileListValidationRequest(null, null, "fail.xlsx", submitter, null)
        testInstance.validateFileList(request)

        val fileSourceRequest = fileSourcesSlot.captured
        assertThat(fileSourceRequest.files).isNull()
        assertThat(fileSourceRequest.rootPath).isNull()
        assertThat(fileSourceRequest.previousVersion).isNull()
        assertThat(fileSourceRequest.onBehalfUser).isNull()
        assertThat(fileSourceRequest.preferredSources).isEmpty()
        assertThat(fileSourceRequest.submitter).isEqualTo(submitter)

        coVerify(exactly = 0) { submissionQueryService.findExtByAccNo("S-BSST0") }
        coVerify(exactly = 1) { fileSourcesService.submissionSources(fileSourceRequest) }
    }

    @Test
    fun `empty file list`(
        @MockK submitter: SecurityUser,
        @MockK onBehalfUser: SecurityUser,
    ) = runTest {
        val fileSourcesSlot = slot<FileSourcesRequest>()
        val empty = tempFolder.createFile("empty.tsv", "Files\tType")

        coEvery { source.getFileList("empty.tsv") } returns empty
        coEvery { fileSourcesService.submissionSources(capture(fileSourcesSlot)) } returns filesSource

        val request = FileListValidationRequest(null, null, "empty.tsv", submitter, onBehalfUser)
        val exception = assertThrows<InvalidFileListException> { testInstance.validateFileList(request) }
        assertThat(exception.message)
            .isEqualTo("Problem processing file list 'empty.tsv': A file list should contain at least one file")

        verify { submissionQueryService wasNot called }
    }
}
