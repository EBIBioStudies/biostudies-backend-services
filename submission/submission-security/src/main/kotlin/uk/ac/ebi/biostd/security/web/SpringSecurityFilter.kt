package uk.ac.ebi.biostd.security.web

import jakarta.servlet.FilterChain
import jakarta.servlet.ServletRequest
import jakarta.servlet.ServletResponse
import jakarta.servlet.http.HttpServletRequest
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.GrantedAuthority
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.web.filter.GenericFilterBean
import org.springframework.web.util.WebUtils
import uk.ac.ebi.biostd.base.isNotBlank
import uk.ac.ebi.biostd.security.integration.components.SecurityFilter
import uk.ac.ebi.biostd.security.integration.components.SecurityQueryService
import uk.ac.ebi.biostd.security.integration.model.api.SecurityUser

const val HEADER_NAME = "X-Session-Token"
const val COOKIE_NAME = "BIOSTDSESS"

internal class SpringSecurityFilter(
    private val environment: String,
    private val securityQueryService: SecurityQueryService,
) : GenericFilterBean(),
    SecurityFilter {
    override fun doFilter(
        request: ServletRequest,
        response: ServletResponse,
        chain: FilterChain,
    ) {
        getSecurityKey(request as HttpServletRequest)
            ?.let { securityQueryService.getUserProfile(it) }
            ?.let { (user, token) -> setSecurityUser(user, token) }
        chain.doFilter(request, response)
    }

    private fun setSecurityUser(
        user: SecurityUser,
        token: String,
    ) {
        SecurityContextHolder.getContext().authentication =
            UsernamePasswordAuthenticationToken(user, token, authorities(user))
    }

    private fun authorities(user: SecurityUser): List<GrantedAuthority> =
        if (user.superuser) listOf(SimpleGrantedAuthority("ADMIN")) else emptyList()

    private fun getSecurityKey(httpRequest: HttpServletRequest): String? {
        val header: String? = httpRequest.getHeader(HEADER_NAME)
        val cookie = WebUtils.getCookie(httpRequest, "$COOKIE_NAME-$environment")

        return when {
            header.isNotBlank() -> header
            cookie != null && cookie.value.isNotBlank() -> cookie.value
            else -> httpRequest.getParameter(COOKIE_NAME)
        }
    }
}
