package uk.ac.ebi.biostd.common.config

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import uk.ac.ebi.biostd.persistence.common.service.SubmissionRequestPersistenceService
import uk.ac.ebi.biostd.submission.domain.extended.ExtSubmissionService
import uk.ac.ebi.biostd.submission.domain.service.RetryHandler
import java.time.Clock

@Configuration
class ApplicationConfig {
    @Bean
    @ConditionalOnProperty(prefix = "app", name = ["retrySubmission"], havingValue = "true")
    fun startApplicationHandler(
        extSubmissionService: ExtSubmissionService,
        requestService: SubmissionRequestPersistenceService,
    ) = RetryHandler(extSubmissionService, requestService)

    @Bean
    fun clock(): Clock = Clock.systemDefaultZone()
}
