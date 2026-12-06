package uk.ac.ebi.biostd.persistence.integration.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Import
import uk.ac.ebi.biostd.persistence.common.service.NotificationsDataService
import uk.ac.ebi.biostd.persistence.integration.services.NotificationsSqlDataService
import uk.ac.ebi.biostd.persistence.repositories.SubmissionRtRepository

@Configuration
@Import(JpaRepositoryConfig::class)
open class NotificationPersistenceConfig {
    @Bean
    internal open fun notificationsDataService(submissionRtRepository: SubmissionRtRepository): NotificationsDataService =
        NotificationsSqlDataService(submissionRtRepository)
}
