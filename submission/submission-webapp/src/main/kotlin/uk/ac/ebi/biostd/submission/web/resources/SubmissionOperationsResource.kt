package uk.ac.ebi.biostd.submission.web.resources

import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile
import uk.ac.ebi.biostd.integration.SerializationService
import uk.ac.ebi.biostd.integration.SubFormat
import uk.ac.ebi.biostd.security.integration.model.api.SecurityUser
import uk.ac.ebi.biostd.stats.web.TempFileGenerator
import uk.ac.ebi.biostd.submission.converters.BioUser
import uk.ac.ebi.biostd.submission.web.handlers.SubmissionsWebHandler
import uk.ac.ebi.biostd.util.file.ExcelReader
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset

@RestController
@RequestMapping("/submissions")
@PreAuthorize("isAuthenticated()")
class SubmissionOperationsResource(
    private val submissionsWebHandler: SubmissionsWebHandler,
    private val serializationService: SerializationService,
    private val tempFileGenerator: TempFileGenerator,
) {
    @PostMapping("/check-pagetab")
    suspend fun checkSubmission(
        @RequestBody body: String,
        @RequestParam(name = "source") source: String,
        @RequestParam(name = "target") target: String,
    ): String {
        val submission = serializationService.deserializeSubmission(body, SubFormat.fromString(source))
        return serializationService.serializeSubmission(submission, SubFormat.fromString(target))
    }

    @PostMapping("/check-pagetab-file-list")
    suspend fun checkFileList(
        @RequestBody body: String,
        @RequestParam(name = "source") source: String,
        @RequestParam(name = "target") target: String,
    ): ResponseEntity<String> {
        val response = ByteArrayOutputStream()
        val files = serializationService.deserializeFileListAsFlow(body.byteInputStream(), SubFormat.fromString(source))
        serializationService.serializeFileList(files, SubFormat.fromString(target), response)
        return ResponseEntity
            .ok()
            .contentType(MediaType.TEXT_PLAIN)
            .body(response.toString(Charset.defaultCharset()))
    }

    @PostMapping("/check-pagetab-file-list-xlsx")
    suspend fun checkFileListXlsx(
        @RequestParam(name = "source") source: MultipartFile,
        @RequestParam(name = "target") target: String,
    ): ResponseEntity<String> {
        val response = ByteArrayOutputStream()
        val excelFile = tempFileGenerator.asFile(source)
        val asTsv = ExcelReader.asTsv(excelFile)

        asTsv.inputStream().use { fileInputStream ->
            val files = serializationService.deserializeFileListAsFlow(fileInputStream, SubFormat.TSV)
            serializationService.serializeFileList(files, SubFormat.fromString(target), response)
        }

        return ResponseEntity
            .ok()
            .contentType(MediaType.TEXT_PLAIN)
            .body(response.toString(Charset.defaultCharset()))
    }

    @DeleteMapping("/{accNo}")
    suspend fun deleteSubmission(
        @BioUser user: SecurityUser,
        @PathVariable accNo: String,
    ): Unit = submissionsWebHandler.deleteSubmission(accNo, user)

    @DeleteMapping
    suspend fun deleteSubmissions(
        @BioUser user: SecurityUser,
        @RequestParam submissions: List<String>,
    ): Unit = submissionsWebHandler.deleteSubmissions(submissions, user)
}
