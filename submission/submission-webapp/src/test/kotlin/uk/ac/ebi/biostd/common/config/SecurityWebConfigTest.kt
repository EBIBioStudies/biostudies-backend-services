package uk.ac.ebi.biostd.common.config

import com.fasterxml.jackson.databind.ObjectMapper
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.impl.annotations.MockK
import io.mockk.junit5.MockKExtension
import jakarta.servlet.http.Cookie
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.springframework.context.annotation.Configuration
import org.springframework.mock.web.MockFilterChain
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.mock.web.MockServletContext
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
import org.springframework.security.web.csrf.CsrfFilter
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext
import org.springframework.web.servlet.config.annotation.EnableWebMvc
import uk.ac.ebi.biostd.common.properties.ApplicationProperties
import uk.ac.ebi.biostd.security.integration.components.SecurityFilter
import uk.ac.ebi.biostd.security.web.HEADER_NAME
import uk.ac.ebi.biostd.security.web.exception.SecurityAccessDeniedHandler
import uk.ac.ebi.biostd.security.web.exception.SecurityAuthEntryPoint

@ExtendWith(MockKExtension::class)
class SecurityWebConfigTest(
    @param:MockK private val securityFilter: SecurityFilter,
    @param:MockK private val properties: ApplicationProperties,
) {
    @BeforeEach
    fun setUp() {
        every { properties.security.environment } returns "test"
    }

    @AfterEach
    fun tearDown() {
        clearAllMocks()
    }

    @ParameterizedTest
    @CsvSource(
        "POST, true,  cross-site,  false, 403",
        "POST, true,  same-site,   false, 403",
        "POST, true,  ,            false, 403",
        "POST, true,  same-origin, false, 200",
        "POST, true,  ,            true,  200",
        "POST, false, ,            false, 200",
        "GET,  true,  cross-site,  false, 200",
    )
    fun csrfProtection(
        method: String,
        hasCookie: Boolean,
        fetchSite: String?,
        hasHeaderToken: Boolean,
        expectedStatus: Int,
    ) {
        AnnotationConfigWebApplicationContext().use { context ->
            context.servletContext = MockServletContext()
            context.register(TestSecurityConfig::class.java)
            context.refresh()

            val config = SecurityWebConfig(securityFilter, SecurityAccessDeniedHandler(MAPPER), SecurityAuthEntryPoint(MAPPER), properties)
            val chain = config.securityFilterChain(context.getBean(HttpSecurity::class.java))
            val csrfFilter = chain.filters.filterIsInstance<CsrfFilter>().single()
            val request = MockHttpServletRequest(method, "/submissions")
            val response = MockHttpServletResponse()
            val next = MockFilterChain()

            if (hasCookie) request.setCookies(Cookie("BIOSTDSESS-test", "token"))
            fetchSite?.let { request.addHeader("Sec-Fetch-Site", it) }
            if (hasHeaderToken) request.addHeader(HEADER_NAME, "token")

            csrfFilter.doFilter(request, response, next)

            assertThat(response.status).isEqualTo(expectedStatus)
            assertThat(next.request == request).isEqualTo(expectedStatus == 200)
        }
    }

    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    @EnableWebSecurity
    class TestSecurityConfig

    private companion object {
        val MAPPER = ObjectMapper()
    }
}
