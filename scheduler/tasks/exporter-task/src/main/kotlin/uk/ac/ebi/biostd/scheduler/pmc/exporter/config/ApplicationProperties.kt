package uk.ac.ebi.biostd.scheduler.pmc.exporter.config

import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.boot.context.properties.NestedConfigurationProperty
import org.springframework.stereotype.Component
import uk.ac.ebi.biostd.scheduler.properties.ExporterMode

@ConfigurationProperties(prefix = "app")
@Component
class ApplicationProperties {
    lateinit var fileName: String
    lateinit var outputPath: String
    lateinit var mode: ExporterMode
    lateinit var tmpFilesPath: String

    @NestedConfigurationProperty
    var bioStudies: BioStudies = BioStudies()

    @NestedConfigurationProperty
    var ftp: Ftp = Ftp()
}

class BioStudies {
    lateinit var url: String
    lateinit var user: String
    lateinit var password: String
}

class Ftp {
    lateinit var host: String
    lateinit var user: String
    lateinit var password: String
    lateinit var port: Number
}
