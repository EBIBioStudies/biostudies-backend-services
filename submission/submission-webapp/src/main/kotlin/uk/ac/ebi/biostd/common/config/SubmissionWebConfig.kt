package uk.ac.ebi.biostd.common.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import uk.ac.ebi.biostd.common.properties.ApplicationProperties
import uk.ac.ebi.biostd.events.service.EventsPublisherService
import uk.ac.ebi.biostd.extended.mapping.to.ToSubmissionMapper
import uk.ac.ebi.biostd.files.service.FileServiceFactory
import uk.ac.ebi.biostd.integration.SerializationService
import uk.ac.ebi.biostd.persistence.common.service.CollectionDataService
import uk.ac.ebi.biostd.persistence.common.service.SubmissionMetaQueryService
import uk.ac.ebi.biostd.persistence.common.service.SubmissionPersistenceQueryService
import uk.ac.ebi.biostd.persistence.common.service.SubmissionPersistenceService
import uk.ac.ebi.biostd.persistence.common.service.SubmissionRequestPersistenceService
import uk.ac.ebi.biostd.security.integration.components.IUserPrivilegesService
import uk.ac.ebi.biostd.security.integration.components.SecurityQueryService
import uk.ac.ebi.biostd.submission.domain.extended.ExtSubmissionQueryService
import uk.ac.ebi.biostd.submission.domain.helpers.CollectionService
import uk.ac.ebi.biostd.submission.domain.helpers.OnBehalfUtils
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
import uk.ac.ebi.biostd.submission.domain.service.SubmissionRequestDraftService
import uk.ac.ebi.biostd.submission.domain.submission.SubmissionQueryService
import uk.ac.ebi.biostd.submission.domain.submission.SubmissionService
import uk.ac.ebi.biostd.submission.domain.submitter.ExtSubmissionSubmitter
import uk.ac.ebi.biostd.submission.domain.submitter.ExtendedSubmissionSubmitter
import uk.ac.ebi.biostd.submission.domain.submitter.LocalExtSubmissionSubmitter
import uk.ac.ebi.biostd.submission.domain.submitter.RemoteExtSubmissionSubmitter
import uk.ac.ebi.biostd.submission.domain.submitter.RemoteSubmitterExecutor
import uk.ac.ebi.biostd.submission.service.AccNoService
import uk.ac.ebi.biostd.submission.service.FileSourcesService
import uk.ac.ebi.biostd.submission.web.handlers.SubmissionsWebHandler
import uk.ac.ebi.biostd.submission.web.handlers.SubmitRequestBuilder
import uk.ac.ebi.biostd.submission.web.handlers.SubmitWebHandler
import uk.ac.ebi.biostd.submission.web.resources.ext.mapping.ExtendedFilePageMapper
import uk.ac.ebi.biostd.submission.web.resources.ext.mapping.ExtendedLinkPageMapper
import uk.ac.ebi.biostd.submission.web.resources.ext.mapping.ExtendedSubmissionPageMapper
import java.net.URI

@Suppress("LongParameterList")
@Configuration
class SubmissionWebConfig {
    @Bean
    fun extendedSubmissionSubmitter(
        remoteSubmitterExecutor: RemoteSubmitterExecutor,
        appProperties: ApplicationProperties,
        requestService: SubmissionRequestPersistenceService,
        requestFilesValidator: SubmissionRequestFilesValidator,
        requestIndexer: SubmissionRequestIndexer,
        requestLoader: SubmissionRequestLoader,
        requestCleanIndexer: SubmissionRequestCleanIndexer,
        requestValidator: SubmissionRequestValidator,
        requestProcessor: SubmissionRequestProcessor,
        submissionReleaser: SubmissionRequestReleaser,
        submissionCleaner: SubmissionRequestCleaner,
        submissionSaver: SubmissionRequestSaver,
        submissionPostProcessor: SubmissionRequestPostProcessor,
        submissionQueryService: ExtSubmissionQueryService,
        eventsPublisherService: EventsPublisherService,
    ): ExtSubmissionSubmitter {
        val local =
            LocalExtSubmissionSubmitter(
                appProperties,
                requestService,
                requestFilesValidator,
                requestIndexer,
                requestLoader,
                requestCleanIndexer,
                requestValidator,
                requestProcessor,
                submissionReleaser,
                submissionCleaner,
                submissionSaver,
                submissionPostProcessor,
                submissionQueryService,
                eventsPublisherService,
            )
        val remote =
            RemoteExtSubmissionSubmitter(
                remoteSubmitterExecutor,
                submissionQueryService,
                requestService,
            )
        return ExtendedSubmissionSubmitter(local, remote, appProperties.submissionTask)
    }

    @Bean
    fun collectionService(
        collectionSqlDataService: CollectionDataService,
        userPrivilegeService: IUserPrivilegesService,
    ): CollectionService = CollectionService(collectionSqlDataService, userPrivilegeService)

    @Bean
    fun submitHandler(
        accNoService: AccNoService,
        submissionService: SubmissionService,
        extSubmissionQueryService: ExtSubmissionQueryService,
        fileSourcesService: FileSourcesService,
        serializationService: SerializationService,
        queryService: SubmissionMetaQueryService,
        fileServiceFactory: FileServiceFactory,
        requestDraftService: SubmissionRequestDraftService,
        appProperties: ApplicationProperties,
    ): SubmitWebHandler =
        SubmitWebHandler(
            accNoService,
            submissionService,
            extSubmissionQueryService,
            fileSourcesService,
            serializationService,
            queryService,
            fileServiceFactory,
            requestDraftService,
            appProperties,
        )

    @Bean
    fun submissionRequestDraftService(
        toSubmissionMapper: ToSubmissionMapper,
        serializationService: SerializationService,
        userPrivilegesService: IUserPrivilegesService,
        submissionQueryService: SubmissionPersistenceQueryService,
        submissionPersistenceService: SubmissionPersistenceService,
        requestPersistenceService: SubmissionRequestPersistenceService,
        accNoService: AccNoService,
    ): SubmissionRequestDraftService =
        SubmissionRequestDraftService(
            toSubmissionMapper,
            serializationService,
            userPrivilegesService,
            submissionQueryService,
            submissionPersistenceService,
            requestPersistenceService,
            accNoService,
        )

    @Bean
    fun submissionHandler(
        submissionService: SubmissionService,
        submissionQueryService: SubmissionQueryService,
    ): SubmissionsWebHandler = SubmissionsWebHandler(submissionService, submissionQueryService)

    @Bean
    fun extPageMapper(properties: ApplicationProperties): ExtendedSubmissionPageMapper =
        ExtendedSubmissionPageMapper(URI.create(properties.instanceBaseUrl))

    @Bean
    fun extFilePageMapper(properties: ApplicationProperties): ExtendedFilePageMapper =
        ExtendedFilePageMapper(URI.create(properties.instanceBaseUrl))

    @Bean
    fun extLinkPageMapper(properties: ApplicationProperties): ExtendedLinkPageMapper =
        ExtendedLinkPageMapper(URI.create(properties.instanceBaseUrl))

    @Bean
    fun submitRequestBuilder(
        onBehalfUtils: OnBehalfUtils,
        properties: ApplicationProperties,
    ): SubmitRequestBuilder = SubmitRequestBuilder(onBehalfUtils, properties.submissionTask)

    @Bean
    fun onBehalfUtils(securityQueryService: SecurityQueryService): OnBehalfUtils = OnBehalfUtils(securityQueryService)
}
