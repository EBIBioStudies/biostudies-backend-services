package uk.ac.ebi.biostd.security.service

import org.springframework.web.reactive.function.client.WebClient
import uk.ac.ebi.biostd.common.properties.SecurityProperties
import uk.ac.ebi.biostd.commons.http.ext.postForObject
import uk.ac.ebi.biostd.security.integration.exception.InvalidCaptchaException
import java.net.URI

internal val VERIFY_URL = URI.create("https://www.google.com/recaptcha/api/siteverify")

class CaptchaVerifier(
    private val client: WebClient,
    private val properties: SecurityProperties,
) {
    fun verifyCaptcha(userKey: String?) {
        if (userKey.isNullOrBlank()) throw InvalidCaptchaException()
        if (checkCaptcha(userKey).success.not()) throw InvalidCaptchaException()
    }

    private fun checkCaptcha(userKey: String): CaptchaCheckResponse {
        return client.postForObject("$VERIFY_URL?secret=${properties.captchaKey}&response=$userKey")
    }
}

internal data class CaptchaCheckResponse(
    val success: Boolean,
)
