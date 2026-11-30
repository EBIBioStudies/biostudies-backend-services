package ac.uk.ebi.biostd.handlers.listeners

import io.mockk.clearAllMocks
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.impl.annotations.MockK
import io.mockk.junit5.MockKExtension
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.springframework.amqp.rabbit.core.RabbitTemplate
import uk.ac.ebi.biostd.extended.events.CleanUpNotification
import uk.ac.ebi.biostd.notifications.service.CleanUpNotificationService
import uk.ac.ebi.biostd.persistence.common.service.NotificationLogDataService

@ExtendWith(MockKExtension::class)
class CleanUpNotificationListenerTest(
    @param:MockK private val rabbitTemplate: RabbitTemplate,
    @param:MockK private val notificationsSender: uk.ac.ebi.biostd.commons.http.slack.NotificationsSender,
    @param:MockK private val notificationService: CleanUpNotificationService,
    @param:MockK private val notificationErrorService: NotificationLogDataService,
) {
    private val testInstance =
        CleanUpNotificationListener(rabbitTemplate, notificationsSender, notificationService, notificationErrorService)

    @AfterEach
    fun afterEach() = clearAllMocks()

    @Test
    fun `cleanup notification`() {
        val notification =
            CleanUpNotification(
                type = "FIRST_WARNING",
                email = "test@ebi.ac.uk",
                username = "Test User",
                lastActivityDate = "2026-06-08",
                cleanUpDate = "2026-08-08",
                emailSubject = "Inactivity notice - Cleanup of your BioStudies workspace",
                emailTemplate = "clean-up-warning",
            )

        every { notificationService.sendCleanUpNotification(notification) } answers { nothing }
        coEvery { notificationErrorService.logNotification(any(), any(), any()) } returns Unit

        testInstance.receiveMessage(notification)

        coVerify(exactly = 1) {
            notificationService.sendCleanUpNotification(notification)
            notificationErrorService.logNotification(notification.email, notification.type, notification)
        }
    }
}
