package ac.uk.ebi.biostd.submission.config

import ac.uk.ebi.biostd.persistence.doc.integration.LockConfig
import ac.uk.ebi.biostd.submission.domain.extended.ExtSubmissionQueryService
import ac.uk.ebi.biostd.submission.domain.extended.ExtSubmissionService
import ac.uk.ebi.biostd.submission.domain.submission.SubmissionQueryService
import ac.uk.ebi.biostd.submission.domain.submission.SubmissionService
import ac.uk.ebi.biostd.submission.domain.submission.SubmissionSubmitter
import ac.uk.ebi.biostd.submission.domain.submitter.ExtSubmissionSubmitter
import ac.uk.ebi.biostd.submission.service.DoiService
import ac.uk.ebi.biostd.submission.stats.service.SubmissionStatsService
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Import
import uk.ac.ebi.biostd.events.service.EventsPublisherService
import uk.ac.ebi.biostd.extended.mapping.to.ToSubmissionMapper
import uk.ac.ebi.biostd.paths.SubmissionFolderResolver
import uk.ac.ebi.biostd.persistence.common.service.SubmissionFilesPersistenceService
import uk.ac.ebi.biostd.persistence.common.service.SubmissionLinksPersistenceService
import uk.ac.ebi.biostd.persistence.common.service.SubmissionPersistenceQueryService
import uk.ac.ebi.biostd.persistence.common.service.SubmissionPersistenceService
import uk.ac.ebi.biostd.persistence.common.service.SubmissionRequestPersistenceService
import uk.ac.ebi.biostd.persistence.common.service.TransferLogDataService
import uk.ac.ebi.biostd.persistence.filesystem.api.FileStorageService
import uk.ac.ebi.biostd.persistence.repositories.UserDataRepository
import uk.ac.ebi.biostd.security.integration.components.IUserPrivilegesService
import uk.ac.ebi.biostd.security.integration.components.SecurityQueryService

@Suppress("LongParameterList")
@Configuration
@Import(
    value = [
        FilePersistenceConfig::class,
        SecurityConfig::class,
        StatsConfig::class,
        SubmitterConfig::class,
        LockConfig::class,
        PmcConfig::class,
    ],
)
class SubmissionConfig {
    @Bean
    fun submissionQueryService(submissionPersistenceQueryService: SubmissionPersistenceQueryService): SubmissionQueryService =
        SubmissionQueryService(submissionPersistenceQueryService)

    @Bean
    fun submissionService(
        submissionPersistenceService: SubmissionPersistenceService,
        submissionPersistenceQueryService: SubmissionPersistenceQueryService,
        userPrivilegeService: IUserPrivilegesService,
        submissionSubmitter: SubmissionSubmitter,
        eventsPublisherService: EventsPublisherService,
        fileStorageService: FileStorageService,
        submissionStatsService: SubmissionStatsService,
        folderResolver: SubmissionFolderResolver,
    ): SubmissionService =
        SubmissionService(
            submissionPersistenceQueryService,
            userPrivilegeService,
            submissionSubmitter,
            eventsPublisherService,
            submissionPersistenceService,
            fileStorageService,
            submissionStatsService,
            folderResolver,
        )

    @Bean
    fun extSubmissionQueryService(
        queryService: SubmissionPersistenceQueryService,
        linksRepository: SubmissionLinksPersistenceService,
        filesRepository: SubmissionFilesPersistenceService,
    ): ExtSubmissionQueryService = ExtSubmissionQueryService(filesRepository, linksRepository, queryService)

    @Bean
    fun extSubmissionService(
        doiService: DoiService,
        toSubmissionMapper: ToSubmissionMapper,
        submissionSubmitter: ExtSubmissionSubmitter,
        submissionPersistenceService: SubmissionPersistenceService,
        submissionPersistenceQueryService: SubmissionPersistenceQueryService,
        userPrivilegeService: IUserPrivilegesService,
        securityQueryService: SecurityQueryService,
        eventsPublisherService: EventsPublisherService,
        requestService: SubmissionRequestPersistenceService,
        userRepository: UserDataRepository,
        transferLogDataService: TransferLogDataService,
    ): ExtSubmissionService =
        ExtSubmissionService(
            doiService,
            toSubmissionMapper,
            submissionSubmitter,
            submissionPersistenceService,
            submissionPersistenceQueryService,
            userPrivilegeService,
            securityQueryService,
            eventsPublisherService,
            requestService,
            userRepository,
            transferLogDataService,
        )
}
