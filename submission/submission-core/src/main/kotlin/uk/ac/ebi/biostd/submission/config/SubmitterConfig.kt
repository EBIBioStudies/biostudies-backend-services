package uk.ac.ebi.biostd.submission.config

import ac.uk.ebi.biostd.persistence.doc.db.data.SubmissionFilesDocDataRepository
import ac.uk.ebi.biostd.persistence.doc.db.reactive.repositories.CleanUpErrorMongoRepository
import ac.uk.ebi.biostd.persistence.doc.db.reactive.repositories.CleanUpLogMongoRepository
import ac.uk.ebi.biostd.persistence.doc.db.reactive.repositories.NotificationErrorMongoRepository
import ac.uk.ebi.biostd.persistence.doc.db.reactive.repositories.NotificationLogMongoRepository
import ac.uk.ebi.biostd.persistence.doc.integration.ExternalConfig
import ac.uk.ebi.biostd.persistence.doc.integration.SerializationConfiguration
import ac.uk.ebi.biostd.persistence.doc.service.CleanUpLogMongoDataService
import ac.uk.ebi.biostd.persistence.doc.service.NotificationLogMongoDataService
import org.springframework.beans.factory.BeanFactory
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Import
import org.springframework.web.reactive.function.client.WebClient
import uk.ac.ebi.biostd.client.cluster.api.ClusterClient
import uk.ac.ebi.biostd.common.properties.ApplicationProperties
import uk.ac.ebi.biostd.coroutines.SuspendRetryTemplate
import uk.ac.ebi.biostd.events.service.EventsPublisherService
import uk.ac.ebi.biostd.extended.mapping.from.ToExtFileListMapper
import uk.ac.ebi.biostd.extended.mapping.from.ToExtLinkListMapper
import uk.ac.ebi.biostd.extended.mapping.from.ToExtSectionMapper
import uk.ac.ebi.biostd.extended.mapping.to.ToSubmissionMapper
import uk.ac.ebi.biostd.extended.serialization.service.ExtSerializationService
import uk.ac.ebi.biostd.extended.serialization.service.FileProcessingService
import uk.ac.ebi.biostd.fire.client.integration.web.FireClient
import uk.ac.ebi.biostd.integration.SerializationService
import uk.ac.ebi.biostd.paths.SubmissionFolderResolver
import uk.ac.ebi.biostd.persistence.common.service.CleanUpLogDataService
import uk.ac.ebi.biostd.persistence.common.service.NotificationLogDataService
import uk.ac.ebi.biostd.persistence.common.service.PersistenceService
import uk.ac.ebi.biostd.persistence.common.service.StatsDataService
import uk.ac.ebi.biostd.persistence.common.service.SubmissionMetaQueryService
import uk.ac.ebi.biostd.persistence.common.service.SubmissionPersistenceQueryService
import uk.ac.ebi.biostd.persistence.common.service.SubmissionPersistenceService
import uk.ac.ebi.biostd.persistence.common.service.SubmissionRequestFilesPersistenceService
import uk.ac.ebi.biostd.persistence.common.service.SubmissionRequestPersistenceService
import uk.ac.ebi.biostd.persistence.filesystem.api.FileStorageService
import uk.ac.ebi.biostd.persistence.filesystem.pagetab.PageTabService
import uk.ac.ebi.biostd.persistence.repositories.UserDataRepository
import uk.ac.ebi.biostd.security.integration.components.IUserPrivilegesService
import uk.ac.ebi.biostd.security.integration.components.SecurityQueryService
import uk.ac.ebi.biostd.serialization.common.FilesResolver
import uk.ac.ebi.biostd.submission.config.GeneralConfig.Companion.DOI_RETRY_TEMPLATE
import uk.ac.ebi.biostd.submission.config.SubmitterConfig.FilesHandlerConfig
import uk.ac.ebi.biostd.submission.config.SubmitterConfig.ServiceConfig
import uk.ac.ebi.biostd.submission.domain.cleanup.ExtUserSpaceCleanUpService
import uk.ac.ebi.biostd.submission.domain.cleanup.LocalUserSpaceCleanUpService
import uk.ac.ebi.biostd.submission.domain.extended.ExtSubmissionQueryService
import uk.ac.ebi.biostd.submission.domain.postprocessing.ExtPostProcessingService
import uk.ac.ebi.biostd.submission.domain.postprocessing.LocalPostProcessingService
import uk.ac.ebi.biostd.submission.domain.request.SubmissionRequestCleanIndexer
import uk.ac.ebi.biostd.submission.domain.request.SubmissionRequestCleaner
import uk.ac.ebi.biostd.submission.domain.request.SubmissionRequestFilesValidator
import uk.ac.ebi.biostd.submission.domain.request.SubmissionRequestIndexer
import uk.ac.ebi.biostd.submission.domain.request.SubmissionRequestLoader
import uk.ac.ebi.biostd.submission.domain.request.SubmissionRequestPostProcessor
import uk.ac.ebi.biostd.submission.domain.request.SubmissionRequestProcessor
import uk.ac.ebi.biostd.submission.domain.request.SubmissionRequestReleaser
import uk.ac.ebi.biostd.submission.domain.request.SubmissionRequestSaver
import uk.ac.ebi.biostd.submission.domain.request.SubmissionRequestValidator
import uk.ac.ebi.biostd.submission.domain.submission.SubFolderResolver
import uk.ac.ebi.biostd.submission.domain.submission.SubmissionProcessor
import uk.ac.ebi.biostd.submission.domain.submission.SubmissionSubmitter
import uk.ac.ebi.biostd.submission.domain.submitter.ExtSubmissionSubmitter
import uk.ac.ebi.biostd.submission.domain.submitter.LocalExtSubmissionSubmitter
import uk.ac.ebi.biostd.submission.domain.submitter.RemoteSubmitterExecutor
import uk.ac.ebi.biostd.submission.service.AccNoService
import uk.ac.ebi.biostd.submission.service.CollectionProcessor
import uk.ac.ebi.biostd.submission.service.DoiService
import uk.ac.ebi.biostd.submission.service.FileSourcesService
import uk.ac.ebi.biostd.submission.service.TimesService
import uk.ac.ebi.biostd.submission.util.AccNoPatternUtil
import uk.ac.ebi.biostd.submission.validator.collection.CollectionValidationService
import uk.ac.ebi.biostd.submission.validator.collection.CollectionValidator
import uk.ac.ebi.biostd.submission.validator.collection.EuToxRiskValidator
import uk.ac.ebi.biostd.submission.validator.filelist.FileListValidator
import java.io.File

@Suppress("LongParameterList", "TooManyFunctions")
@Configuration
@Import(
    ServiceConfig::class,
    FilesHandlerConfig::class,
    SecurityConfig::class,
    SerializationConfiguration::class,
    ExternalConfig::class,
)
class SubmitterConfig(
    private val properties: ApplicationProperties,
) {
    @Bean
    fun requestFileValidator(
        requestService: SubmissionRequestPersistenceService,
        extSerializationService: ExtSerializationService,
        fileSourcesService: FileSourcesService,
        securityService: SecurityQueryService,
        toExtSectionMapper: ToExtSectionMapper,
        queryService: SubmissionPersistenceQueryService,
        appProperties: ApplicationProperties,
        pageTabService: PageTabService,
    ): SubmissionRequestFilesValidator =
        SubmissionRequestFilesValidator(
            requestService,
            extSerializationService,
            fileSourcesService,
            securityService,
            toExtSectionMapper,
            queryService,
            pageTabService,
            appProperties,
        )

    @Bean
    fun requestIndexer(
        serializationService: ExtSerializationService,
        requestService: SubmissionRequestPersistenceService,
        filesRequestService: SubmissionRequestFilesPersistenceService,
    ): SubmissionRequestIndexer =
        SubmissionRequestIndexer(
            serializationService,
            requestService,
            filesRequestService,
        )

    @Bean
    fun requestToCleanIndexer(
        serializationService: ExtSerializationService,
        queryService: SubmissionPersistenceQueryService,
        filesRequestService: SubmissionRequestFilesPersistenceService,
        requestService: SubmissionRequestPersistenceService,
    ): SubmissionRequestCleanIndexer =
        SubmissionRequestCleanIndexer(
            properties.persistence.concurrency,
            serializationService,
            queryService,
            filesRequestService,
            requestService,
        )

    @Bean
    fun requestValidator(
        userPrivilegesService: IUserPrivilegesService,
        queryService: SubmissionPersistenceQueryService,
        requestService: SubmissionRequestPersistenceService,
        applicationProperties: ApplicationProperties,
    ): SubmissionRequestValidator =
        SubmissionRequestValidator(
            userPrivilegesService,
            queryService,
            requestService,
            applicationProperties.security,
        )

    @Bean
    fun requestLoader(
        filesRequestService: SubmissionRequestFilesPersistenceService,
        requestService: SubmissionRequestPersistenceService,
    ): SubmissionRequestLoader =
        SubmissionRequestLoader(
            properties.persistence.concurrency,
            File(properties.fire.tempDirPath),
            filesRequestService,
            requestService,
        )

    @Bean
    fun requestSaver(
        requestService: SubmissionRequestPersistenceService,
        fileProcessingService: FileProcessingService,
        persistenceService: SubmissionPersistenceService,
        filesRequestService: SubmissionRequestFilesPersistenceService,
    ): SubmissionRequestSaver =
        SubmissionRequestSaver(
            requestService,
            fileProcessingService,
            persistenceService,
            filesRequestService,
        )

    @Bean
    fun requestProcessor(
        storageService: FileStorageService,
        requestService: SubmissionRequestPersistenceService,
        filesRequestService: SubmissionRequestFilesPersistenceService,
    ): SubmissionRequestProcessor =
        SubmissionRequestProcessor(
            properties.persistence.concurrency,
            storageService,
            requestService,
            filesRequestService,
        )

    @Bean
    fun submissionReleaser(
        fileStorageService: FileStorageService,
        requestService: SubmissionRequestPersistenceService,
        submissionPersistenceQueryService: SubmissionPersistenceQueryService,
        filesRequestService: SubmissionRequestFilesPersistenceService,
    ): SubmissionRequestReleaser =
        SubmissionRequestReleaser(
            properties.persistence.concurrency,
            fileStorageService,
            submissionPersistenceQueryService,
            requestService,
            filesRequestService,
        )

    @Bean
    fun submissionCleaner(
        queryService: SubmissionPersistenceQueryService,
        storageService: FileStorageService,
        requestService: SubmissionRequestPersistenceService,
        filesRequestService: SubmissionRequestFilesPersistenceService,
    ): SubmissionRequestCleaner =
        SubmissionRequestCleaner(
            properties.persistence.concurrency,
            queryService,
            storageService,
            requestService,
            filesRequestService,
        )

    @Bean
    fun submissionPostProcessor(
        requestService: SubmissionRequestPersistenceService,
        localPostProcessingService: LocalPostProcessingService,
    ): SubmissionRequestPostProcessor = SubmissionRequestPostProcessor(requestService, localPostProcessingService)

    @Bean
    @ConditionalOnMissingBean(ExtSubmissionSubmitter::class)
    fun localExtSubmissionSubmitter(
        appProperties: ApplicationProperties,
        requestService: SubmissionRequestPersistenceService,
        submissionQueryService: ExtSubmissionQueryService,
        requestFilesValidator: SubmissionRequestFilesValidator,
        requestIndexer: SubmissionRequestIndexer,
        requestLoader: SubmissionRequestLoader,
        requestToCleanIndexed: SubmissionRequestCleanIndexer,
        requestValidator: SubmissionRequestValidator,
        requestProcessor: SubmissionRequestProcessor,
        submissionReleaser: SubmissionRequestReleaser,
        submissionCleaner: SubmissionRequestCleaner,
        submissionSaver: SubmissionRequestSaver,
        submissionRequestProcessor: SubmissionRequestPostProcessor,
        eventsPublisherService: EventsPublisherService,
    ): ExtSubmissionSubmitter =
        LocalExtSubmissionSubmitter(
            appProperties,
            requestService,
            requestFilesValidator,
            requestIndexer,
            requestLoader,
            requestToCleanIndexed,
            requestValidator,
            requestProcessor,
            submissionReleaser,
            submissionCleaner,
            submissionSaver,
            submissionRequestProcessor,
            submissionQueryService,
            eventsPublisherService,
        )

    @Bean
    fun submissionSubmitter(
        extSubmissionSubmitter: ExtSubmissionSubmitter,
        submissionProcessor: SubmissionProcessor,
        collectionValidationService: CollectionValidationService,
        requestPersistenceService: SubmissionRequestPersistenceService,
    ): SubmissionSubmitter =
        SubmissionSubmitter(
            extSubmissionSubmitter,
            submissionProcessor,
            collectionValidationService,
            requestPersistenceService,
        )

    @Bean
    fun localPostProcessingService(
        pageTabService: PageTabService,
        statsDataService: StatsDataService,
        fileStorageService: FileStorageService,
        subFolderResolver: SubmissionFolderResolver,
        extSerializationService: ExtSerializationService,
        extSubQueryService: SubmissionPersistenceQueryService,
        filesRequestService: SubmissionRequestFilesPersistenceService,
        submissionFileRepository: SubmissionFilesDocDataRepository,
        toSimpleSubmissionMapper: ToSubmissionMapper,
        doiService: DoiService,
        appProperties: ApplicationProperties,
    ): LocalPostProcessingService =
        LocalPostProcessingService(
            pageTabService,
            statsDataService,
            fileStorageService,
            subFolderResolver,
            extSerializationService,
            extSubQueryService,
            filesRequestService,
            submissionFileRepository,
            toSimpleSubmissionMapper,
            appProperties.cleanUp,
            doiService,
        )

    @Bean
    fun notificationErrorDataService(
        notificationLogRepo: NotificationLogMongoRepository,
        notificationErrorMongoRepo: NotificationErrorMongoRepository,
    ): NotificationLogDataService = NotificationLogMongoDataService(notificationLogRepo, notificationErrorMongoRepo)

    @Bean
    fun cleanUpLogDataService(
        cleanUpLogMongoRepository: CleanUpLogMongoRepository,
        cleanUpErrorMongoRepository: CleanUpErrorMongoRepository,
    ): CleanUpLogDataService = CleanUpLogMongoDataService(cleanUpLogMongoRepository, cleanUpErrorMongoRepository)

    @Bean
    fun extPostProcessingService(
        localPostProcessingService: LocalPostProcessingService,
        remoteSubmitterExecutor: RemoteSubmitterExecutor,
    ): ExtPostProcessingService = ExtPostProcessingService(localPostProcessingService, remoteSubmitterExecutor)

    @Bean
    fun localUserSpaceCleanUpService(
        clusterClient: ClusterClient,
        userRepository: UserDataRepository,
        properties: ApplicationProperties,
        securityQueryService: SecurityQueryService,
        eventsPublisherService: EventsPublisherService,
        notificationErrorService: NotificationLogDataService,
        cleanUpLogDataService: CleanUpLogDataService,
    ): LocalUserSpaceCleanUpService =
        LocalUserSpaceCleanUpService(
            clusterClient,
            userRepository,
            properties.cleanUp,
            securityQueryService,
            cleanUpLogDataService,
            eventsPublisherService,
            notificationErrorService,
        )

    @Bean
    fun extUserSpaceCleanUpService(
        localUserSpaceCleanUpService: LocalUserSpaceCleanUpService,
        remoteSubmitterExecutor: RemoteSubmitterExecutor,
    ): ExtUserSpaceCleanUpService = ExtUserSpaceCleanUpService(remoteSubmitterExecutor, localUserSpaceCleanUpService)

    @Bean
    fun submissionProcessor(
        doiService: DoiService,
        timesService: TimesService,
        collectionProcessor: CollectionProcessor,
        properties: ApplicationProperties,
        toExtSectionMapper: ToExtSectionMapper,
    ): SubmissionProcessor =
        SubmissionProcessor(
            doiService,
            timesService,
            collectionProcessor,
            properties,
            toExtSectionMapper,
        )

    @Configuration
    class ToExtendedConfiguration {
        @Bean
        fun toExtSection(
            toExtFileListMapper: ToExtFileListMapper,
            toExtLinkListMapper: ToExtLinkListMapper,
        ): ToExtSectionMapper = ToExtSectionMapper(toExtFileListMapper, toExtLinkListMapper)

        @Bean
        fun toExtFileList(
            extSerializationService: ExtSerializationService,
            serializationService: SerializationService,
            filesResolver: FilesResolver,
        ): ToExtFileListMapper = ToExtFileListMapper(extSerializationService, serializationService, filesResolver)

        @Bean
        fun toExtLinkList(
            extSerializationService: ExtSerializationService,
            serializationService: SerializationService,
            filesResolver: FilesResolver,
        ): ToExtLinkListMapper = ToExtLinkListMapper(extSerializationService, serializationService, filesResolver)
    }

    @Configuration
    class FilesHandlerConfig {
        @Bean
        fun folderResolver(appProperties: ApplicationProperties): SubmissionFolderResolver = SubFolderResolver(appProperties)
    }

    @Configuration
    @EnableConfigurationProperties
    class ServiceConfig(
        private val service: PersistenceService,
        private val queryService: SubmissionMetaQueryService,
        private val userPrivilegesService: IUserPrivilegesService,
        private val properties: ApplicationProperties,
    ) {
        @Bean
        fun accNoPatternUtil() = AccNoPatternUtil()

        @Bean
        fun doiService(
            webClient: WebClient,
            @Qualifier(DOI_RETRY_TEMPLATE) suspendRetryTemplate: SuspendRetryTemplate,
        ): DoiService = DoiService(webClient, properties.doi, suspendRetryTemplate)

        @Bean
        fun accNoService() = AccNoService(service, accNoPatternUtil(), userPrivilegesService, queryService, properties.subBasePath)

        @Bean
        fun parentInfoService(beanFactory: BeanFactory) = CollectionValidationService(beanFactory, queryService)

        @Bean
        fun projectInfoService() = CollectionProcessor(service, accNoPatternUtil(), userPrivilegesService)

        @Bean
        fun timesService() = TimesService(userPrivilegesService)
    }

    @Configuration
    class ValidatorConfig {
        @Bean
        fun webClient(): WebClient = WebClient.builder().build()

        @Bean
        fun fileListValidator(
            fileSourcesService: FileSourcesService,
            serializationService: SerializationService,
            submissionQueryService: SubmissionPersistenceQueryService,
        ): FileListValidator = FileListValidator(fileSourcesService, serializationService, submissionQueryService)

        @Bean(name = ["EuToxRiskValidator"])
        fun euToxRiskValidator(
            client: WebClient,
            applicationProperties: ApplicationProperties,
            fireClient: FireClient,
        ): CollectionValidator = EuToxRiskValidator(client, applicationProperties.validator, fireClient)
    }
}
