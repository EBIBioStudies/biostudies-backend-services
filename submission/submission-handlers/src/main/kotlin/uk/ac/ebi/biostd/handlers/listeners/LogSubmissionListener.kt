package uk.ac.ebi.biostd.handlers.listeners

import mu.KotlinLogging
import org.springframework.amqp.rabbit.annotation.RabbitListener
import uk.ac.ebi.biostd.extended.events.SubmissionMessage
import uk.ac.ebi.biostd.handlers.config.LOG_QUEUE

private val logger = KotlinLogging.logger {}

class LogSubmissionListener {
    @RabbitListener(queues = [LOG_QUEUE])
    fun receiveMessage(submission: SubmissionMessage) {
        logger.info { "Received message for submission ${submission.accNo}" }
    }
}
