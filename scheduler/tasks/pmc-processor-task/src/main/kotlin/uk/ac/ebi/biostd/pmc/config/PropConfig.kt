package uk.ac.ebi.biostd.pmc.config

import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import uk.ac.ebi.biostd.scheduler.properties.PmcImporterProperties

@Configuration
@EnableConfigurationProperties
class PropConfig {
    @Bean
    @ConfigurationProperties("app.data")
    fun properties() = PmcImporterProperties()
}
