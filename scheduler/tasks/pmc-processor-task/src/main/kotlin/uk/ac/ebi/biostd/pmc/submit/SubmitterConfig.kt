package uk.ac.ebi.biostd.pmc.submit

import ac.uk.ebi.pmc.persistence.domain.ErrorsService
import ac.uk.ebi.pmc.persistence.domain.SubmissionService
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Lazy
import uk.ac.ebi.biostd.client.integration.web.BioWebClient
import uk.ac.ebi.biostd.client.integration.web.SecurityWebClient
import uk.ac.ebi.biostd.scheduler.properties.PmcImporterProperties

@Configuration
@Lazy
class SubmitterConfig {
    @Bean
    fun bioWebClient(properties: PmcImporterProperties) =
        SecurityWebClient
            .create(requireNotNull(properties.bioStudiesUrl) { "biostudies system url is required" })
            .getAuthenticatedClient(
                requireNotNull(properties.bioStudiesUser) { "biostudies user name need to be configured" },
                requireNotNull(properties.bioStudiesPassword) { "biostudies user password name need to be configured" },
            )

    @Bean
    fun pmcSubmitter(
        bioWebClient: BioWebClient,
        errorsDocService: ErrorsService,
        submissionDocService: SubmissionService,
    ) = PmcSubmitter(bioWebClient, errorsDocService, submissionDocService)
}
