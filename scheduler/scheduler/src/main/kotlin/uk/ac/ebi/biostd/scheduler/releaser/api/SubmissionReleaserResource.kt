package uk.ac.ebi.biostd.scheduler.releaser.api

import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseBody
import org.springframework.web.bind.annotation.RestController
import uk.ac.ebi.biostd.client.cluster.model.Job
import uk.ac.ebi.biostd.scheduler.releaser.domain.SubmissionReleaserTrigger

@RestController
@RequestMapping("/internal/api/releaser")
internal class SubmissionReleaserResource(
    private val submissionReleaserTrigger: SubmissionReleaserTrigger,
) {
    @PostMapping("/release")
    @ResponseBody
    suspend fun releaseSubmissions(): Job = submissionReleaserTrigger.triggerSubmissionReleaser()

    @PostMapping("/notify")
    @ResponseBody
    suspend fun notifySubmissionsRelease(): Job = submissionReleaserTrigger.triggerSubmissionReleaseNotifier()
}
