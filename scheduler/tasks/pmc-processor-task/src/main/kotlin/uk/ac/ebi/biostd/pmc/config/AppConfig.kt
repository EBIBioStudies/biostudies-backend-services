package uk.ac.ebi.biostd.pmc.config

import ac.uk.ebi.pmc.config.PersistenceConfig
import ac.uk.ebi.pmc.persistence.domain.ErrorsService
import ac.uk.ebi.pmc.persistence.domain.InputFilesService
import ac.uk.ebi.pmc.persistence.domain.SubmissionService
import ac.uk.ebi.pmc.persistence.repository.ErrorsDataRepository
import ac.uk.ebi.pmc.persistence.repository.InputFilesDataRepository
import ac.uk.ebi.pmc.persistence.repository.SubFileDataRepository
import ac.uk.ebi.pmc.persistence.repository.SubmissionDataRepository
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Import
import uk.ac.ebi.biostd.common.SerializationConfig
import uk.ac.ebi.biostd.commons.http.slack.NotificationsSender
import uk.ac.ebi.biostd.integration.SerializationService
import uk.ac.ebi.biostd.pmc.PmcTaskExecutor
import uk.ac.ebi.biostd.pmc.client.PmcApi
import uk.ac.ebi.biostd.pmc.load.LoaderConfig
import uk.ac.ebi.biostd.pmc.process.ProcessorConfig
import uk.ac.ebi.biostd.pmc.process.util.FileDownloader
import uk.ac.ebi.biostd.pmc.submit.SubmitterConfig
import uk.ac.ebi.biostd.scheduler.properties.PmcImporterProperties

@Configuration
@Import(
    value = [
        PropConfig::class,
        PersistenceConfig::class,
        NotificationsConfig::class,
        WebConfig::class,
        LoaderConfig::class,
        ProcessorConfig::class,
        SubmitterConfig::class,
    ],
)
@EnableConfigurationProperties
class AppConfig {
    @Bean
    fun pmcTaskExecutor(
        properties: PmcImporterProperties,
        notificationSender: NotificationsSender,
    ) = PmcTaskExecutor(properties, notificationSender)

    @Bean
    fun serializationService(): SerializationService = SerializationConfig.serializationService()

    @Bean
    fun fileDownloader(pmcApi: PmcApi): FileDownloader = FileDownloader(pmcApi)

    @Bean
    fun submissionService(
        subRepository: SubmissionDataRepository,
        fileRepository: SubFileDataRepository,
        serializationService: SerializationService,
    ): SubmissionService = SubmissionService(subRepository, fileRepository, serializationService)

    @Bean
    fun errorsService(
        repository: ErrorsDataRepository,
        submissionService: SubmissionService,
    ): ErrorsService = ErrorsService(repository, submissionService)

    @Bean
    fun inputFilesService(repository: InputFilesDataRepository): InputFilesService = InputFilesService(repository)
}
