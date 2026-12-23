package uk.ac.ebi.biostd.common.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Import
import org.springframework.http.HttpMethod.GET
import org.springframework.http.HttpMethod.POST
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter
import org.springframework.web.util.WebUtils
import uk.ac.ebi.biostd.common.properties.ApplicationProperties
import uk.ac.ebi.biostd.security.integration.components.SecurityFilter
import uk.ac.ebi.biostd.security.web.COOKIE_NAME
import uk.ac.ebi.biostd.security.web.HEADER_NAME
import uk.ac.ebi.biostd.security.web.exception.SecurityAccessDeniedHandler
import uk.ac.ebi.biostd.security.web.exception.SecurityAuthEntryPoint
import uk.ac.ebi.biostd.submission.config.FilePersistenceConfig
import uk.ac.ebi.biostd.submission.config.SecurityConfig

@Configuration
@EnableWebSecurity
@Import(value = [SecurityConfig::class, FilePersistenceConfig::class])
class SecurityWebConfig(
    private val securityFilter: SecurityFilter,
    private val accessDeniedHandler: SecurityAccessDeniedHandler,
    private val authEntryPoint: SecurityAuthEntryPoint,
    properties: ApplicationProperties,
) {
    private val sessionCookieName = "$COOKIE_NAME-${properties.security.environment}"

    @Bean
    fun securityFilterChain(http: HttpSecurity): SecurityFilterChain {
        http
            .csrf { csrf ->
                csrf.ignoringRequestMatchers(
                    { request ->
                        WebUtils.getCookie(request, sessionCookieName) == null ||
                            !request.getHeader(HEADER_NAME).isNullOrBlank() ||
                            request.getHeader(SEC_FETCH_SITE) == FETCH_SITE_SAME_ORIGIN
                    },
                )
            }
            .addFilterBefore(securityFilter, BasicAuthenticationFilter::class.java)
            .sessionManagement { session ->
                session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
            }.authorizeHttpRequests { auth ->
                auth
                    .requestMatchers(GET, "/internal/security/users/extended/**")
                    .permitAll()
                    .requestMatchers(GET, "/internal/submissions/extended/**")
                    .permitAll()
                    .requestMatchers(GET, "/submissions/*")
                    .permitAll()
                    .requestMatchers(GET, "/stats/report/**")
                    .permitAll()
                    .requestMatchers("/submissions/ftp/*")
                    .permitAll()
                    .requestMatchers("/auth/**")
                    .permitAll()
                    .requestMatchers("/v2/**")
                    .permitAll()
                    .requestMatchers("/webjars/**")
                    .permitAll()
                    .requestMatchers("/actuator/**")
                    .permitAll()
                    .requestMatchers("/fire/**")
                    .permitAll()
                    .requestMatchers(
                        POST,
                        "/internal/auth/activate",
                        "/internal/auth/check-registration",
                        "/internal/pmc/loadDbLinks",
                        "/internal/pmc/loadLinks",
                        "/internal/pmc/loadLinksRemotly",
                    )
                    .permitAll()
                    .anyRequest()
                    .fullyAuthenticated()
            }.exceptionHandling { exceptions ->
                exceptions
                    .accessDeniedHandler(accessDeniedHandler)
                    .authenticationEntryPoint(authEntryPoint)
            }

        return http.build()
    }

    private companion object {
        const val SEC_FETCH_SITE = "Sec-Fetch-Site"
        const val FETCH_SITE_SAME_ORIGIN = "same-origin"
    }
}
