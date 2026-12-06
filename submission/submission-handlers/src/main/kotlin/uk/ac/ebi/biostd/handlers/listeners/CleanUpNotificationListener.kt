package uk.ac.ebi.biostd.handlers.listeners

import kotlinx.coroutines.runBlocking
import mu.KotlinLogging
import org.springframework.amqp.rabbit.annotation.RabbitListener
import org.springframework.amqp.rabbit.core.RabbitTemplate
import uk.ac.ebi.biostd.common.events.BIOSTUDIES_EXCHANGE
import uk.ac.ebi.biostd.commons.http.slack.Alert
import uk.ac.ebi.biostd.commons.http.slack.NotificationsSender
import uk.ac.ebi.biostd.extended.events.CleanUpNotification
import uk.ac.ebi.biostd.handlers.common.HANDLERS_SUBSYSTEM
import uk.ac.ebi.biostd.handlers.common.SYSTEM_NAME
import uk.ac.ebi.biostd.handlers.config.CLEANUP_NOTIFICATIONS_QUEUE
import uk.ac.ebi.biostd.handlers.config.NOTIFICATIONS_FAILED_REQUEST_ROUTING_KEY
import uk.ac.ebi.biostd.notifications.service.CleanUpNotificationService
import uk.ac.ebi.biostd.persistence.common.service.NotificationLogDataService

private val logger = KotlinLogging.logger {}
private const val ERROR_MESSAGE = "Problem processing cleanup notification for user %s"

class CleanUpNotificationListener(
    private val rabbitTemplate: RabbitTemplate,
    private val notificationsSender: NotificationsSender,
    private val cleanUpNotificationService: CleanUpNotificationService,
    private val notificationLogDataService: NotificationLogDataService,
) {
    @RabbitListener(queues = [CLEANUP_NOTIFICATIONS_QUEUE])
    fun receiveMessage(notification: CleanUpNotification) {
        logger.info { "Processing cleanup notification for user '${notification.email}'" }

        runBlocking {
            runCatching {
                cleanUpNotificationService.sendCleanUpNotification(notification)
                notificationLogDataService.logNotification(
                    key = notification.email,
                    notification = notification,
                    notificationType = notification.type,
                )
            }.onFailure { onError(notification, it) }
        }
    }

    private suspend fun onError(
        notification: CleanUpNotification,
        exception: Throwable,
    ) {
        val message = String.format(ERROR_MESSAGE, notification.email)
        logger.error { message }
        rabbitTemplate.convertAndSend(BIOSTUDIES_EXCHANGE, NOTIFICATIONS_FAILED_REQUEST_ROUTING_KEY, notification)
        notificationsSender.send(Alert(SYSTEM_NAME, HANDLERS_SUBSYSTEM, message))
        notificationLogDataService.logNotificationError(
            key = notification.email,
            notification = notification,
            notificationType = notification.type,
            errorMessage = exception.localizedMessage,
        )
    }
}
