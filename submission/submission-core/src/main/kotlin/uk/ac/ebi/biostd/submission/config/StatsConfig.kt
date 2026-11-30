package uk.ac.ebi.biostd.submission.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import uk.ac.ebi.biostd.common.properties.ApplicationProperties
import uk.ac.ebi.biostd.persistence.common.service.StatsDataService
import uk.ac.ebi.biostd.submission.stats.common.StatsFileHandler
import uk.ac.ebi.biostd.submission.stats.service.StatsReporterService
import uk.ac.ebi.biostd.submission.stats.service.SubmissionStatsService

@Configuration
class StatsConfig {
    @Bean
    fun statsFileHandler(): StatsFileHandler = StatsFileHandler()

    @Bean
    fun submissionStatsService(
        statsFileHandler: StatsFileHandler,
        submissionStatsService: StatsDataService,
    ): SubmissionStatsService = SubmissionStatsService(statsFileHandler, submissionStatsService)

    @Bean
    fun statsReporterService(
        statsDataService: StatsDataService,
        applicationProperties: ApplicationProperties,
    ): StatsReporterService = StatsReporterService(statsDataService, applicationProperties.persistence)
}
