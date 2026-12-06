package uk.ac.ebi.biostd.notifications.service

import uk.ac.ebi.biostd.common.properties.NotificationProperties
import uk.ac.ebi.biostd.extended.events.CleanUpNotification
import uk.ac.ebi.biostd.notifications.integration.templates.CleanUpNotificationModel
import uk.ac.ebi.biostd.notifications.integration.templates.CleanUpNotificationTemplate
import uk.ac.ebi.biostd.notifications.model.Email
import uk.ac.ebi.biostd.notifications.util.TemplateLoader

class CleanUpNotificationService(
    private val templateLoader: TemplateLoader,
    private val simpleEmailService: SimpleEmailService,
    private val properties: NotificationProperties,
) {
    fun sendCleanUpNotification(notification: CleanUpNotification) {
        val templateContent = templateLoader.loadTemplate("cleanup/${notification.emailTemplate}.html")
        val cleanUpModel =
            CleanUpNotificationModel(
                username = notification.username,
                lastActivityDate = notification.lastActivityDate,
                cleanUpDate = notification.cleanUpDate,
            )
        val email =
            Email(
                from = EMAIL_FROM,
                to = notification.email,
                bcc = properties.bccEmail,
                subject = notification.emailSubject,
                content = CleanUpNotificationTemplate(templateContent).render(cleanUpModel),
            )

        simpleEmailService.send(email)
    }
}
