package uk.ac.ebi.biostd.stats.web

import org.springframework.http.HttpHeaders.CONTENT_TYPE
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile
import uk.ac.ebi.biostd.model.UpdateResult
import uk.ac.ebi.biostd.model.constants.MULTIPART_FORM_DATA
import uk.ac.ebi.biostd.submission.stats.service.SubmissionStatsService

@RestController
@RequestMapping("/internal/stats")
@PreAuthorize("hasAuthority('ADMIN')")
class StatsInternalResource(
    private val submissionStatsService: SubmissionStatsService,
    private val tmpFileGenerator: TempFileGenerator,
) {
    @PostMapping("/{type}/increment", headers = ["$CONTENT_TYPE=$MULTIPART_FORM_DATA"])
    suspend fun increment(
        @PathVariable type: String,
        @RequestParam("stats") stats: MultipartFile,
    ): UpdateResult {
        val statFile = tmpFileGenerator.asFile(stats)
        return submissionStatsService.increment(type, statFile)
    }
}
