package uk.ac.ebi.biostd.pmc.process

import ac.uk.ebi.pmc.persistence.domain.ErrorsService
import ac.uk.ebi.pmc.persistence.domain.SubmissionService
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Lazy
import uk.ac.ebi.biostd.integration.SerializationService
import uk.ac.ebi.biostd.pmc.process.util.FileDownloader
import uk.ac.ebi.biostd.scheduler.properties.PmcImporterProperties

@Configuration
@Lazy
class ProcessorConfig {
    @Bean
    fun pmcProcessor(
        errorsDocService: ErrorsService,
        serializationService: SerializationService,
        submissionDocService: SubmissionService,
        fileDownloader: FileDownloader,
        properties: PmcImporterProperties,
    ): PmcProcessor = PmcProcessor(serializationService, errorsDocService, submissionDocService, fileDownloader, properties)
}
