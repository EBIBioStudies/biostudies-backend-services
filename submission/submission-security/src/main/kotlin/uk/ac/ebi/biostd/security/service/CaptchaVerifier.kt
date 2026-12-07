package uk.ac.ebi.biostd.security.service

import org.springframework.web.reactive.function.client.WebClient
import uk.ac.ebi.biostd.common.properties.SecurityProperties
import uk.ac.ebi.biostd.commons.http.builder.linkedMultiValueMapOf
import uk.ac.ebi.biostd.commons.http.ext.retrieveBlocking
import uk.ac.ebi.biostd.security.integration.exception.InvalidCaptchaException
import java.net.URI

class CaptchaVerifier(
    private val client: WebClient,
    private val properties: SecurityProperties,
) {
    fun verifyCaptcha(userKey: String?) {
        if (userKey.isNullOrBlank()) throw InvalidCaptchaException()
        if (checkCaptcha(userKey).success.not()) throw InvalidCaptchaException()
    }

    private fun checkCaptcha(userKey: String): CaptchaCheckResponse {
        val form = linkedMultiValueMapOf(SECRET_FIELD to properties.captchaKey, RESPONSE_FIELD to userKey)
        return client.post().uri(VERIFY_URL).bodyValue(form).retrieveBlocking<CaptchaCheckResponse>()!!
    }

    private companion object {
        val VERIFY_URL = URI.create("https://www.google.com/recaptcha/api/siteverify")
        const val SECRET_FIELD = "secret"
        const val RESPONSE_FIELD = "response"
    }
}

internal data class CaptchaCheckResponse(
    val success: Boolean,
)
