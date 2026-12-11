package uk.ac.ebi.biostd.submission.web.resources.ext

import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import uk.ac.ebi.biostd.extended.model.ExtFile
import uk.ac.ebi.biostd.extended.model.ExtLink
import uk.ac.ebi.biostd.extended.model.ExtSubmission
import uk.ac.ebi.biostd.extended.model.WebExtPage
import uk.ac.ebi.biostd.submission.domain.extended.ExtFileListFilesRequest
import uk.ac.ebi.biostd.submission.domain.extended.ExtLinkListFilesRequest
import uk.ac.ebi.biostd.submission.domain.extended.ExtPageRequest
import uk.ac.ebi.biostd.submission.domain.extended.ExtSubPageRequest
import uk.ac.ebi.biostd.submission.domain.extended.ExtSubmissionQueryService
import uk.ac.ebi.biostd.submission.web.resources.ext.mapping.ExtendedFilePageMapper
import uk.ac.ebi.biostd.submission.web.resources.ext.mapping.ExtendedLinkPageMapper
import uk.ac.ebi.biostd.submission.web.resources.ext.mapping.ExtendedSubmissionPageMapper

@RestController
@RequestMapping("/internal/submissions/extended")
@Suppress("TooManyFunctions")
class ExtQuerySubmissionResource(
    private val extendedFilePageMapper: ExtendedFilePageMapper,
    private val extendedLinkPageMapper: ExtendedLinkPageMapper,
    private val extPageMapper: ExtendedSubmissionPageMapper,
    private val extSubmissionQueryService: ExtSubmissionQueryService,
) {
    @GetMapping("/{accNo}/fileList/{*path}")
    suspend fun fileListFiles(
        @PathVariable accNo: String,
        @PathVariable path: String,
        @ModelAttribute request: ExtPageRequest,
    ): WebExtPage<ExtFile> {
        val pageRequest = ExtFileListFilesRequest(accNo, path.removePrefix("/"), request)
        val files = extSubmissionQueryService.getReferencedFiles(pageRequest)
        return extendedFilePageMapper.asExtPage(files, pageRequest)
    }

    @GetMapping("/{accNo}/linkList/{*linkListName}")
    suspend fun linkListLinks(
        @PathVariable accNo: String,
        @PathVariable linkListName: String,
        @ModelAttribute request: ExtPageRequest,
    ): WebExtPage<ExtLink> {
        val pageRequest = ExtLinkListFilesRequest(accNo, linkListName.removePrefix("/"), request)
        val links = extSubmissionQueryService.getReferencedLinks(pageRequest)
        return extendedLinkPageMapper.asExtPage(links, pageRequest)
    }

    @GetMapping
    suspend fun submissions(
        @ModelAttribute request: ExtSubPageRequest,
    ): WebExtPage<ExtSubmission> {
        val submissions = extSubmissionQueryService.getExtendedSubmissions(request)
        return extPageMapper.asExtPage(submissions, request)
    }
}
