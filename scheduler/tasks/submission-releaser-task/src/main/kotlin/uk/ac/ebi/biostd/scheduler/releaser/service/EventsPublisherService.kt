package uk.ac.ebi.biostd.scheduler.releaser.service

import org.springframework.amqp.rabbit.core.RabbitTemplate
import uk.ac.ebi.biostd.common.events.BIOSTUDIES_EXCHANGE
import uk.ac.ebi.biostd.common.events.SUBMISSIONS_PUBLISHED_ROUTING_KEY
import uk.ac.ebi.biostd.events.config.EventsProperties
import uk.ac.ebi.biostd.extended.events.SubmissionMessage

class EventsPublisherService(
    private val rabbitTemplate: RabbitTemplate,
    private val eventsProperties: EventsProperties,
) {
    fun subToBePublished(
        accNo: String,
        owner: String,
    ) = rabbitTemplate.convertAndSend(
        BIOSTUDIES_EXCHANGE,
        SUBMISSIONS_PUBLISHED_ROUTING_KEY,
        SubmissionMessage.createNew(accNo, owner, eventsProperties.instanceBaseUrl),
    )
}
