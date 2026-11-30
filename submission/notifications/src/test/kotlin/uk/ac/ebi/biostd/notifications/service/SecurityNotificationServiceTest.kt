package uk.ac.ebi.biostd.notifications.service

import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.impl.annotations.MockK
import io.mockk.junit5.MockKExtension
import io.mockk.slot
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import uk.ac.ebi.biostd.common.properties.NotificationProperties
import uk.ac.ebi.biostd.extended.events.SecurityNotification
import uk.ac.ebi.biostd.extended.events.SecurityNotificationType.ACTIVATION
import uk.ac.ebi.biostd.extended.events.SecurityNotificationType.ACTIVATION_BY_EMAIL
import uk.ac.ebi.biostd.extended.events.SecurityNotificationType.PASSWORD_RESET
import uk.ac.ebi.biostd.notifications.model.Email
import uk.ac.ebi.biostd.notifications.util.TemplateLoader

@ExtendWith(MockKExtension::class)
class SecurityNotificationServiceTest(
    @param:MockK private val templateLoader: TemplateLoader,
    @param:MockK private val properties: NotificationProperties,
    @param:MockK private val simpleEmailService: SimpleEmailService,
) {
    private val testInstance = SecurityNotificationService(templateLoader, simpleEmailService, properties)

    @BeforeEach
    fun beforeEach() = clearAllMocks()

    @Test
    fun `activation notification`() {
        val activationEmail = slot<Email>()
        val notification =
            SecurityNotification(TEST_EMAIL, "Test User", "activationCode", "activation-link", ACTIVATION)

        every { properties.bccEmail } returns BBC_EMAIL
        every { templateLoader.loadTemplate("security/activation.html") } returns "activation"
        every { simpleEmailService.send(capture(activationEmail)) } answers { nothing }

        testInstance.sendActivationNotification(notification)

        val email = activationEmail.captured
        verify(exactly = 1) { simpleEmailService.send(email) }
        assertEmail(email, "BioStudies Account Activation", "activation")
    }

    @Test
    fun `activation by email notification`() {
        val activationEmail = slot<Email>()
        val notification =
            SecurityNotification(TEST_EMAIL, "Test User", "activationCode", "activation-link", ACTIVATION_BY_EMAIL)

        every { properties.bccEmail } returns BBC_EMAIL
        every { templateLoader.loadTemplate("security/activation-by-email.html") } returns "activation"
        every { simpleEmailService.send(capture(activationEmail)) } answers { nothing }

        testInstance.sendActivationByEmailNotification(notification)

        val email = activationEmail.captured
        verify(exactly = 1) { simpleEmailService.send(email) }
        assertEmail(email, "BioStudies Account Password Setup", "activation")
    }

    @Test
    fun `password reset notification`() {
        val resetEmail = slot<Email>()
        val notification =
            SecurityNotification(TEST_EMAIL, "Test User", "activationCode", "password-reset-link", PASSWORD_RESET)

        every { properties.bccEmail } returns BBC_EMAIL
        every { templateLoader.loadTemplate("security/reset-password.html") } returns "reset password"
        every { simpleEmailService.send(capture(resetEmail)) } answers { nothing }

        testInstance.sendPasswordResetNotification(notification)

        val email = resetEmail.captured
        verify(exactly = 1) { simpleEmailService.send(email) }
        assertEmail(email, "BioStudies Account Password Reset", "reset password")
    }

    private fun assertEmail(
        email: Email,
        subject: String,
        content: String,
    ) {
        assertThat(email.from).isEqualTo(EMAIL_FROM)
        assertThat(email.to).isEqualTo(TEST_EMAIL)
        assertThat(email.subject).isEqualTo(subject)
        assertThat(email.content).isEqualTo(content)
    }

    companion object {
        private const val TEST_EMAIL = "test@ebi.ac.uk"
        private const val BBC_EMAIL = "test-2@ebi.ac.uk"
    }
}
