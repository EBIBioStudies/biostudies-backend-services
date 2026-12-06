package uk.ac.ebi.biostd.notifications.integration

import org.springframework.core.io.ResourceLoader
import org.springframework.mail.javamail.JavaMailSenderImpl
import org.springframework.web.reactive.function.client.WebClient
import uk.ac.ebi.biostd.common.properties.NotificationProperties
import uk.ac.ebi.biostd.notifications.api.RtClient
import uk.ac.ebi.biostd.notifications.service.CleanUpNotificationService
import uk.ac.ebi.biostd.notifications.service.RtNotificationService
import uk.ac.ebi.biostd.notifications.service.RtTicketService
import uk.ac.ebi.biostd.notifications.service.SecurityNotificationService
import uk.ac.ebi.biostd.notifications.service.SimpleEmailService
import uk.ac.ebi.biostd.notifications.service.UrgentNotificationService
import uk.ac.ebi.biostd.notifications.util.TemplateLoader
import uk.ac.ebi.biostd.persistence.common.service.NotificationsDataService

class NotificationConfig(
    private val resourceLoader: ResourceLoader,
    private val properties: NotificationProperties,
    private val notificationDataService: NotificationsDataService,
) {
    fun rtNotificationService(): RtNotificationService = rtNotificationService

    fun securityNotificationService(): SecurityNotificationService = securityNotificationService

    fun cleanUpNotificationService(): CleanUpNotificationService = cleanUpNotificationService

    fun urgentNotificationService(): UrgentNotificationService = urgentNotificationService

    private val webClient by lazy { WebClient.builder().build() }

    private val emailService by lazy { SimpleEmailService(mailSender) }

    private val templateLoader by lazy { TemplateLoader(resourceLoader) }

    private val securityNotificationService by lazy {
        SecurityNotificationService(
            templateLoader,
            emailService,
            properties,
        )
    }

    private val cleanUpNotificationService by lazy {
        CleanUpNotificationService(
            templateLoader,
            emailService,
            properties,
        )
    }

    private val urgentNotificationService by lazy { UrgentNotificationService(properties, emailService) }

    private val mailSender by lazy {
        JavaMailSenderImpl().apply {
            javaMailProperties = properties.asProperties()
        }
    }

    private val rtTicketService: RtTicketService by lazy {
        RtTicketService(notificationDataService, properties, RtClient(properties.rt, webClient))
    }

    private val rtNotificationService: RtNotificationService by lazy {
        RtNotificationService(templateLoader, rtTicketService)
    }
}
