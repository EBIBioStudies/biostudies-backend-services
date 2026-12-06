package uk.ac.ebi.biostd.pmc

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.autoconfigure.data.mongo.MongoReactiveDataAutoConfiguration
import org.springframework.boot.autoconfigure.mongo.MongoReactiveAutoConfiguration
import org.springframework.boot.runApplication
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Import
import uk.ac.ebi.biostd.pmc.config.AppConfig

@Configuration
@Import(value = [AppConfig::class])
class MainConfig {
    @Bean
    fun commandLineRunner(pmcTaskExecutor: PmcTaskExecutor) = PmcCommandLineRunner(pmcTaskExecutor)
}

@SpringBootApplication(exclude = [MongoReactiveAutoConfiguration::class, MongoReactiveDataAutoConfiguration::class])
class PmcProcessorApp

@Suppress("SpreadOperator")
fun main(args: Array<String>) {
    runApplication<PmcProcessorApp>(*args)
}
