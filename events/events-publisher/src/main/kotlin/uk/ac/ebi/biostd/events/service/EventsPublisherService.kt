package uk.ac.ebi.biostd.events.service

import org.springframework.amqp.rabbit.core.RabbitTemplate
import uk.ac.ebi.biostd.common.events.BIOSTUDIES_EXCHANGE
import uk.ac.ebi.biostd.common.events.CLEANUP_NOTIFICATIONS_ROUTING_KEY
import uk.ac.ebi.biostd.common.events.SECURITY_NOTIFICATIONS_ROUTING_KEY
import uk.ac.ebi.biostd.common.events.SUBMISSIONS_FAILED_REQUEST_ROUTING_KEY
import uk.ac.ebi.biostd.common.events.SUBMISSIONS_PARTIAL_UPDATE_ROUTING_KEY
import uk.ac.ebi.biostd.common.events.SUBMISSIONS_ROUTING_KEY
import uk.ac.ebi.biostd.common.events.URGENT_NOTIFICATIONS_ROUTING_KEY
import uk.ac.ebi.biostd.common.properties.SubmissionNotificationsProperties
import uk.ac.ebi.biostd.events.config.EventsProperties
import uk.ac.ebi.biostd.extended.events.CleanUpNotification
import uk.ac.ebi.biostd.extended.events.RequestCheckedReleased
import uk.ac.ebi.biostd.extended.events.RequestCleaned
import uk.ac.ebi.biostd.extended.events.RequestCreated
import uk.ac.ebi.biostd.extended.events.RequestFilesCopied
import uk.ac.ebi.biostd.extended.events.RequestFilesValidated
import uk.ac.ebi.biostd.extended.events.RequestFinalized
import uk.ac.ebi.biostd.extended.events.RequestIndexed
import uk.ac.ebi.biostd.extended.events.RequestLoaded
import uk.ac.ebi.biostd.extended.events.RequestMessage
import uk.ac.ebi.biostd.extended.events.RequestPersisted
import uk.ac.ebi.biostd.extended.events.RequestPostProcessed
import uk.ac.ebi.biostd.extended.events.RequestToCleanIndexed
import uk.ac.ebi.biostd.extended.events.RequestValidated
import uk.ac.ebi.biostd.extended.events.SecurityNotification
import uk.ac.ebi.biostd.extended.events.SubmissionMessage
import uk.ac.ebi.biostd.extended.events.UrgentNotification

@Suppress("TooManyFunctions")
class EventsPublisherService(
    private val rabbitTemplate: RabbitTemplate,
    private val eventsProperties: EventsProperties,
    private val notificationsProperties: SubmissionNotificationsProperties,
) {
    fun securityNotification(notification: SecurityNotification) =
        rabbitTemplate.convertAndSend(BIOSTUDIES_EXCHANGE, SECURITY_NOTIFICATIONS_ROUTING_KEY, notification)

    fun cleanupNotification(notification: CleanUpNotification) =
        rabbitTemplate.convertAndSend(BIOSTUDIES_EXCHANGE, CLEANUP_NOTIFICATIONS_ROUTING_KEY, notification)

    fun urgentNotification(notification: UrgentNotification) =
        rabbitTemplate.convertAndSend(BIOSTUDIES_EXCHANGE, URGENT_NOTIFICATIONS_ROUTING_KEY, notification)

    fun requestFilesCopied(
        accNo: String,
        version: Int,
    ) {
        rabbitTemplate.convertAndSend(
            BIOSTUDIES_EXCHANGE,
            notificationsProperties.requestRoutingKey,
            RequestFilesCopied(accNo, version),
        )
    }

    fun filesValidated(
        accNo: String,
        version: Int,
    ) = rabbitTemplate.convertAndSend(
        BIOSTUDIES_EXCHANGE,
        notificationsProperties.requestRoutingKey,
        RequestFilesValidated(accNo, version),
    )

    fun requestIndexed(
        accNo: String,
        version: Int,
    ) = rabbitTemplate.convertAndSend(
        BIOSTUDIES_EXCHANGE,
        notificationsProperties.requestRoutingKey,
        RequestIndexed(accNo, version),
    )

    fun requestLoaded(
        accNo: String,
        version: Int,
    ) = rabbitTemplate.convertAndSend(
        BIOSTUDIES_EXCHANGE,
        notificationsProperties.requestRoutingKey,
        RequestLoaded(accNo, version),
    )

    fun requestIndexedToClean(
        accNo: String,
        version: Int,
    ) = rabbitTemplate.convertAndSend(
        BIOSTUDIES_EXCHANGE,
        notificationsProperties.requestRoutingKey,
        RequestToCleanIndexed(accNo, version),
    )

    fun requestValidated(
        accNo: String,
        version: Int,
    ) = rabbitTemplate.convertAndSend(
        BIOSTUDIES_EXCHANGE,
        notificationsProperties.requestRoutingKey,
        RequestValidated(accNo, version),
    )

    fun requestCleaned(
        accNo: String,
        version: Int,
    ) = rabbitTemplate.convertAndSend(
        BIOSTUDIES_EXCHANGE,
        notificationsProperties.requestRoutingKey,
        RequestCleaned(accNo, version),
    )

    fun requestCheckedRelease(
        accNo: String,
        version: Int,
    ) = rabbitTemplate.convertAndSend(
        BIOSTUDIES_EXCHANGE,
        notificationsProperties.requestRoutingKey,
        RequestCheckedReleased(accNo, version),
    )

    fun submissionPersisted(
        accNo: String,
        version: Int,
    ) = rabbitTemplate.convertAndSend(
        BIOSTUDIES_EXCHANGE,
        notificationsProperties.requestRoutingKey,
        RequestPersisted(accNo, version),
    )

    fun submissionRequest(
        accNo: String,
        version: Int,
    ) = rabbitTemplate.convertAndSend(
        BIOSTUDIES_EXCHANGE,
        notificationsProperties.requestRoutingKey,
        RequestCreated(accNo, version),
    )

    fun submissionFinalized(
        accNo: String,
        version: Int,
    ) = rabbitTemplate.convertAndSend(
        BIOSTUDIES_EXCHANGE,
        notificationsProperties.requestRoutingKey,
        RequestFinalized(accNo, version),
    )

    fun submissionPostProcessed(
        accNo: String,
        version: Int,
    ) = rabbitTemplate.convertAndSend(
        BIOSTUDIES_EXCHANGE,
        SUBMISSIONS_PARTIAL_UPDATE_ROUTING_KEY,
        RequestPostProcessed(accNo, version),
    )

    fun submissionSubmitted(
        accNo: String,
        owner: String,
    ) = rabbitTemplate.convertAndSend(
        BIOSTUDIES_EXCHANGE,
        SUBMISSIONS_ROUTING_KEY,
        submissionMessage(accNo, owner),
    )

    fun submissionFailed(request: RequestMessage) =
        rabbitTemplate.convertAndSend(BIOSTUDIES_EXCHANGE, SUBMISSIONS_FAILED_REQUEST_ROUTING_KEY, request)

    fun submissionsRefresh(
        accNo: String,
        owner: String,
    ) = rabbitTemplate.convertAndSend(
        BIOSTUDIES_EXCHANGE,
        SUBMISSIONS_PARTIAL_UPDATE_ROUTING_KEY,
        submissionMessage(accNo, owner),
    )

    private fun submissionMessage(
        accNo: String,
        owner: String,
    ): SubmissionMessage = SubmissionMessage.createNew(accNo, owner, eventsProperties.instanceBaseUrl)
}
