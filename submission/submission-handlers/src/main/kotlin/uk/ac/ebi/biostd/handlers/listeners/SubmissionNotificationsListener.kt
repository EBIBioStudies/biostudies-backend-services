package uk.ac.ebi.biostd.handlers.listeners

import kotlinx.coroutines.runBlocking
import mu.KotlinLogging
import org.springframework.amqp.rabbit.annotation.RabbitListener
import org.springframework.amqp.rabbit.core.RabbitTemplate
import uk.ac.ebi.biostd.common.events.BIOSTUDIES_EXCHANGE
import uk.ac.ebi.biostd.common.properties.NotificationProperties
import uk.ac.ebi.biostd.commons.http.slack.Alert
import uk.ac.ebi.biostd.commons.http.slack.NotificationsSender
import uk.ac.ebi.biostd.extended.events.FailedRequestMessage
import uk.ac.ebi.biostd.extended.events.SubmissionMessage
import uk.ac.ebi.biostd.extended.model.ExtSubmission
import uk.ac.ebi.biostd.handlers.api.BioStudiesWebConsumer
import uk.ac.ebi.biostd.handlers.common.HANDLERS_SUBSYSTEM
import uk.ac.ebi.biostd.handlers.common.SYSTEM_NAME
import uk.ac.ebi.biostd.handlers.config.FAILED_SUBMISSIONS_NOTIFICATIONS_QUEUE
import uk.ac.ebi.biostd.handlers.config.NOTIFICATIONS_FAILED_REQUEST_ROUTING_KEY
import uk.ac.ebi.biostd.handlers.config.RELEASE_NOTIFICATIONS_QUEUE
import uk.ac.ebi.biostd.handlers.config.SUBMIT_NOTIFICATIONS_QUEUE
import uk.ac.ebi.biostd.notifications.service.RtNotificationService
import uk.ac.ebi.biostd.persistence.common.service.NotificationLogDataService

class SubmissionNotificationsListener(
    private val rabbitTemplate: RabbitTemplate,
    private val webConsumer: BioStudiesWebConsumer,
    private val notificationsSender: NotificationsSender,
    private val rtNotificationService: RtNotificationService,
    private val notificationProps: NotificationProperties,
    private val notificationLogDataService: NotificationLogDataService,
) {
    @RabbitListener(queues = [SUBMIT_NOTIFICATIONS_QUEUE])
    fun receiveSubmissionMessage(message: SubmissionMessage) {
        logger.info { "Submission Notification for submission: ${message.accNo}" }

        notifySafely(message, SUCCESSFUL_SUBMISSION_NOTIFICATION) {
            val owner = webConsumer.getExtUser(message.extUserUrl)
            logger.info { "Notifying user: ${owner.email}. Notifications enabled: ${owner.notificationsEnabled}" }
            if (owner.notificationsEnabled) {
                val sub = webConsumer.getExtSubmission(message.extTabUrl)
                val uiUrl = getUiUrl(sub)
                rtNotificationService.notifySuccessfulSubmission(sub, owner.fullName, uiUrl, notificationProps.stUrl)
            }
        }
    }

    @RabbitListener(queues = [RELEASE_NOTIFICATIONS_QUEUE])
    fun receiveSubmissionReleaseMessage(message: SubmissionMessage) {
        logger.info { "Release notification for ${message.accNo}" }

        notifySafely(message, RELEASE_NOTIFICATION) {
            val owner = webConsumer.getExtUser(message.extUserUrl)
            if (owner.notificationsEnabled) {
                val sub = webConsumer.getExtSubmission(message.extTabUrl)
                val uiUrl = getUiUrl(sub)
                rtNotificationService.notifySubmissionRelease(sub, owner.fullName, uiUrl, notificationProps.stUrl)
            }
        }
    }

    @RabbitListener(queues = [FAILED_SUBMISSIONS_NOTIFICATIONS_QUEUE])
    fun receiveFailedSubmissionMessage(msg: FailedRequestMessage) {
        val errorMessage = "Problem processing submission '${msg.accNo}' with version ${msg.version}."
        runBlocking {
            notificationsSender.send(Alert(SYSTEM_NAME, HANDLERS_SUBSYSTEM, errorMessage))
        }
    }

    private fun notifySafely(
        message: SubmissionMessage,
        type: String,
        notifyFunction: SubmissionMessage.() -> Unit,
    ) = runBlocking {
        runCatching {
            notifyFunction(message)
            notificationLogDataService.logNotification(message.accNo, type, message)
        }.onFailure {
            onError(message)
            val error = it.message ?: it.localizedMessage
            val errorMsg = "Error processing notification of type '$type' for submission '${message.accNo}: $error"
            logger.error(it) { errorMsg }
            logger.error { "Failed notification payload: $message" }
            notificationLogDataService.logNotificationError(message.accNo, errorMsg, type, message)
        }
    }

    private suspend fun onError(message: SubmissionMessage) {
        rabbitTemplate.convertAndSend(BIOSTUDIES_EXCHANGE, NOTIFICATIONS_FAILED_REQUEST_ROUTING_KEY, message)
        notificationsSender.send(Alert(SYSTEM_NAME, HANDLERS_SUBSYSTEM, String.format(ERROR_MESSAGE, message.accNo)))
    }

    private fun getUiUrl(submission: ExtSubmission): String =
        when (val col = submission.collections.firstOrNull()) {
            null -> notificationProps.uiUrl
            else -> "${notificationProps.uiUrl}/${col.accNo.lowercase()}"
        }

    companion object {
        private val logger = KotlinLogging.logger {}

        private const val ERROR_MESSAGE = "Problem processing notification for submission %s"
        private const val RELEASE_NOTIFICATION = "Release Notification"
        private const val SUCCESSFUL_SUBMISSION_NOTIFICATION = "Successful Submission Notification"
    }
}
