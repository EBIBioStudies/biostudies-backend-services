package uk.ac.ebi.biostd.security.service

import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.impl.annotations.MockK
import io.mockk.junit5.MockKExtension
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.extension.ExtendWith
import org.springframework.web.reactive.function.client.WebClient
import org.springframework.web.reactive.function.client.WebClient.RequestBodySpec
import uk.ac.ebi.biostd.common.properties.SecurityProperties
import uk.ac.ebi.biostd.commons.http.builder.linkedMultiValueMapOf
import uk.ac.ebi.biostd.security.integration.exception.InvalidCaptchaException
import java.net.URI

@ExtendWith(MockKExtension::class)
internal class CaptchaVerifierTest(
    @param:MockK private val client: WebClient,
    @param:MockK private val requestSpec: RequestBodySpec,
    @param:MockK private val properties: SecurityProperties,
) {
    private val testInstance = CaptchaVerifier(client, properties)

    @BeforeEach
    fun beforeEach() {
        every { properties.captchaKey } returns APP_KEY
        every { client.post().uri(EXPECTED_VERIFY_URL) } returns requestSpec
        every { requestSpec.bodyValue(linkedMultiValueMapOf("secret" to APP_KEY, "response" to USER_CAPTCHA)) } returns requestSpec
    }

    @AfterEach
    fun afterEach() {
        clearAllMocks()
    }

    @Test
    fun verifyCaptchaWhenNoCaptcha() {
        assertThrows<InvalidCaptchaException> { testInstance.verifyCaptcha(null) }
    }

    @Test
    fun verifyCaptchaWhenInvalid() {
        every {
            requestSpec.retrieve().bodyToMono(CaptchaCheckResponse::class.java).block()
        } returns CaptchaCheckResponse(false)

        assertThrows<InvalidCaptchaException> { testInstance.verifyCaptcha(USER_CAPTCHA) }
    }

    @Test
    fun verifyCaptchaWhenValid() {
        every {
            requestSpec.retrieve().bodyToMono(CaptchaCheckResponse::class.java).block()
        } returns CaptchaCheckResponse(true)

        testInstance.verifyCaptcha(USER_CAPTCHA)
    }

    private companion object {
        val EXPECTED_VERIFY_URL = URI.create("https://www.google.com/recaptcha/api/siteverify")
        const val USER_CAPTCHA = "captcha+value&data"
        const val APP_KEY = "app-key"
    }
}
