package uk.ac.ebi.biostd.submission.config

import ac.uk.ebi.biostd.persistence.doc.service.DistributedLockService
import ac.uk.ebi.biostd.persistence.doc.service.PmcSubmissionQueryService
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.scheduling.annotation.EnableScheduling
import uk.ac.ebi.biostd.client.pmc.PmcClient
import uk.ac.ebi.biostd.common.properties.ApplicationProperties
import uk.ac.ebi.biostd.extended.serialization.service.ExtSerializationService
import uk.ac.ebi.biostd.security.integration.components.SecurityQueryService
import uk.ac.ebi.biostd.submission.domain.extended.ExtSubmissionQueryService
import uk.ac.ebi.biostd.submission.domain.extended.ExtSubmissionService
import uk.ac.ebi.biostd.submission.domain.submitter.RemoteSubmitterExecutor
import uk.ac.ebi.biostd.submission.pmc.PmcLinksLoader
import uk.ac.ebi.biostd.submission.pmc.PmcLinksProcessor
import uk.ac.ebi.biostd.submission.pmc.PmcRemoteLinksLoader

@EnableScheduling
@Configuration
class PmcConfig(
    val applicationProperties: ApplicationProperties,
) {
    @Bean
    fun pmcLinksLoader(
        queryService: ExtSubmissionQueryService,
        serializationService: ExtSerializationService,
    ): PmcLinksLoader =
        PmcLinksLoader(
            PmcClient.createClient(applicationProperties.pmc.authToken),
            queryService,
            serializationService,
        )

    @Bean
    fun pmcLinksProcessor(
        pmcSubmissionsService: PmcSubmissionQueryService,
        submissionService: ExtSubmissionService,
        securityQueryService: SecurityQueryService,
        pmcLinksLoader: PmcLinksLoader,
        distributedLockService: DistributedLockService,
    ): PmcLinksProcessor =
        PmcLinksProcessor(
            pmcSubmissionsService,
            submissionService,
            securityQueryService,
            pmcLinksLoader,
            distributedLockService,
        )

    @Bean
    fun pmcRemoteLinksLoader(remoteSubmitterExecutor: RemoteSubmitterExecutor): PmcRemoteLinksLoader =
        PmcRemoteLinksLoader(remoteSubmitterExecutor)
}
