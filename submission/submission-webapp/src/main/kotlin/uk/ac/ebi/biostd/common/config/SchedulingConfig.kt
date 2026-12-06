package uk.ac.ebi.biostd.common.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.scheduling.annotation.EnableScheduling
import uk.ac.ebi.biostd.admin.operations.OperationsScheduler
import uk.ac.ebi.biostd.admin.operations.OperationsService
import uk.ac.ebi.biostd.common.properties.ApplicationProperties
import uk.ac.ebi.biostd.migration.service.MigrationService
import uk.ac.ebi.biostd.persistence.common.service.SubmissionRequestPersistenceService
import uk.ac.ebi.biostd.stats.web.TempFileGenerator
import uk.ac.ebi.biostd.submission.domain.cleanup.ExtUserSpaceCleanUpService
import uk.ac.ebi.biostd.submission.pmc.PmcLinksProcessor
import uk.ac.ebi.biostd.submission.stats.service.StatsReporterService

@Configuration
@EnableScheduling
class SchedulingConfig {
    @Bean
    fun operationsService(
        applicationProperties: ApplicationProperties,
        persistenceService: SubmissionRequestPersistenceService,
        tempFileGenerator: TempFileGenerator,
    ): OperationsService = OperationsService(applicationProperties, persistenceService, tempFileGenerator)

    @Bean
    fun operationsScheduler(
        applicationProperties: ApplicationProperties,
        statsReporterService: StatsReporterService,
        migrationService: MigrationService,
        operationsService: OperationsService,
        pmcLinksProcessor: PmcLinksProcessor,
        userSpaceCleanUpService: ExtUserSpaceCleanUpService,
    ): OperationsScheduler =
        OperationsScheduler(
            applicationProperties,
            operationsService,
            migrationService,
            pmcLinksProcessor,
            statsReporterService,
            userSpaceCleanUpService,
        )
}
