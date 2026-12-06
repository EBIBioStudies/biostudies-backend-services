package uk.ac.ebi.biostd.migration.config

import ac.uk.ebi.biostd.persistence.doc.db.data.SubmissionRequestDocDataRepository
import ac.uk.ebi.biostd.persistence.doc.db.data.SubmissionStatsDataRepository
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import uk.ac.ebi.biostd.common.properties.ApplicationProperties
import uk.ac.ebi.biostd.migration.service.MigrationService
import uk.ac.ebi.biostd.submission.domain.extended.ExtSubmissionService

@Configuration
class MigrationConfig {
    @Bean
    fun migrationService(
        applicationProperties: ApplicationProperties,
        statsRepository: SubmissionStatsDataRepository,
        submissionRequestRepository: SubmissionRequestDocDataRepository,
        extSubmissionService: ExtSubmissionService,
    ): MigrationService =
        MigrationService(
            applicationProperties.migration,
            statsRepository,
            submissionRequestRepository,
            extSubmissionService,
        )
}
