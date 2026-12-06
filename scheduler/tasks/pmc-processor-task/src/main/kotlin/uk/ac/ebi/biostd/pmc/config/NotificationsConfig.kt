package uk.ac.ebi.biostd.pmc.config

import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.web.reactive.function.client.WebClient
import uk.ac.ebi.biostd.commons.http.slack.NotificationsSender
import uk.ac.ebi.biostd.scheduler.properties.PmcImporterProperties

@Configuration
internal class NotificationsConfig {
    @Bean
    @Qualifier(BEAN_QUALIFIER)
    fun pmcWebClient(): WebClient = WebClient.builder().build()

    @Bean
    fun notificationsSender(
        @Qualifier(BEAN_QUALIFIER) pmcWebClient: WebClient,
        appProperties: PmcImporterProperties,
    ): NotificationsSender = NotificationsSender(pmcWebClient, appProperties.notificationsUrl)

    companion object {
        const val BEAN_QUALIFIER = "pmcWebClient"
    }
}
