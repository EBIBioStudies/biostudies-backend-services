package uk.ac.ebi.biostd.submission.web.resources.ext

import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import uk.ac.ebi.biostd.submission.domain.postprocessing.ExtPostProcessingService
import uk.ac.ebi.biostd.submission.domain.postprocessing.ExtPostProcessingService.PostProcessMode

@RestController
@RequestMapping("/internal/submissions/extended")
class ExtSubmissionPostProcessResource(
    private val extPostProcessingService: ExtPostProcessingService,
) {
    @PostMapping("/post-process")
    suspend fun postProcessAll() {
        extPostProcessingService.postProcessAll()
    }

    @PostMapping("/{accNo}/post-process")
    suspend fun postProcessSubmission(
        @PathVariable accNo: String,
        @RequestParam remote: Boolean = false,
    ) {
        extPostProcessingService.postProcess(accNo, PostProcessMode.ALL, remote)
    }

    @PostMapping("/{accNo}/post-process/stats")
    suspend fun calculateSubmissionStats(
        @PathVariable accNo: String,
        @RequestParam remote: Boolean = false,
    ) = extPostProcessingService.postProcess(accNo, PostProcessMode.STATS, remote)

    @PostMapping("/{accNo}/post-process/inner-files")
    suspend fun generateInnerSubmissionFiles(
        @PathVariable accNo: String,
        @RequestParam remote: Boolean = false,
    ) {
        extPostProcessingService.postProcess(accNo, PostProcessMode.INNER_FILES, remote)
    }

    @PostMapping("/{accNo}/post-process/fallback-pagetab")
    suspend fun generateFallbackSubmissionPageTab(
        @PathVariable accNo: String,
        @RequestParam remote: Boolean = false,
    ) = extPostProcessingService.postProcess(accNo, PostProcessMode.PAGETAB, remote)

    @PostMapping("/{accNo}/post-process/doi")
    suspend fun generateDoi(
        @PathVariable accNo: String,
        @RequestParam remote: Boolean = false,
    ) = extPostProcessingService.postProcess(accNo, PostProcessMode.DOI, remote)

    @PostMapping("/{accNo}/post-process/cleanup")
    suspend fun cleanUpUserSourceFiles(
        @PathVariable accNo: String,
        @RequestParam remote: Boolean = false,
    ) = extPostProcessingService.postProcess(accNo, PostProcessMode.CLEAN_UP, remote)
}
