package uk.ac.ebi.biostd.security.web

import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseBody
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import uk.ac.ebi.biostd.api.security.ActivateByEmailRequest
import uk.ac.ebi.biostd.api.security.ChangePasswordRequest
import uk.ac.ebi.biostd.api.security.CheckUserRequest
import uk.ac.ebi.biostd.api.security.LoginRequest
import uk.ac.ebi.biostd.api.security.LogoutRequest
import uk.ac.ebi.biostd.api.security.RegisterRequest
import uk.ac.ebi.biostd.api.security.ResetPasswordRequest
import uk.ac.ebi.biostd.api.security.RetryActivationRequest
import uk.ac.ebi.biostd.api.security.UserProfile
import uk.ac.ebi.biostd.model.User
import uk.ac.ebi.biostd.model.constants.APPLICATION_JSON
import uk.ac.ebi.biostd.security.integration.components.ISecurityService
import uk.ac.ebi.biostd.security.integration.components.SecurityQueryService
import uk.ac.ebi.biostd.security.integration.model.api.SecurityUser

@RestController
@RequestMapping("/auth", produces = [APPLICATION_JSON])
@Suppress("TooManyFunctions")
class SecurityResource(
    private val securityMapper: SecurityMapper,
    private val securityService: ISecurityService,
    private val securityQueryService: SecurityQueryService,
) {
    @PostMapping("/register")
    @ResponseStatus(value = HttpStatus.CREATED)
    suspend fun register(
        @Valid @RequestBody register: RegisterRequest,
    ) {
        securityService.registerUser(register)
    }

    @PostMapping("/check-registration")
    @ResponseBody
    fun checkUser(
        @Valid @RequestBody register: CheckUserRequest,
    ): SecurityUser = securityQueryService.getOrCreateInactive(register.userEmail, register.userName)

    @PostMapping("/login")
    @ResponseBody
    fun login(
        @RequestBody loginRequest: LoginRequest,
    ): UserProfile = securityMapper.toUserProfile(securityService.login(loginRequest))

    @PostMapping("/logout")
    @ResponseBody
    fun logout(
        @RequestBody logoutRequest: LogoutRequest,
    ) = securityService.logout(logoutRequest.sessid)

    @PostMapping("/activate")
    @ResponseBody
    fun activate(
        @RequestBody request: ActivateByEmailRequest,
    ): Unit = securityService.generateActivationKey(request)

    @PostMapping("/activate/{activationKey}")
    @ResponseBody
    suspend fun activateByActivationKey(
        @PathVariable activationKey: String,
    ) {
        securityService.activate(activationKey)
    }

    @PostMapping("/retryact")
    @ResponseBody
    fun retryActivation(
        @RequestBody request: RetryActivationRequest,
    ) = securityService.retryRegistration(request)

    @PostMapping("/password/reset")
    @ResponseBody
    fun resetPassword(
        @RequestBody request: ResetPasswordRequest,
    ) = securityService.resetPassword(request)

    @PostMapping("/password/change")
    @ResponseBody
    suspend fun changePassword(
        @RequestBody request: ChangePasswordRequest,
    ): User = securityService.changePassword(request)

    @GetMapping("/profile")
    @PreAuthorize("isAuthenticated()")
    @ResponseBody
    fun userProfile(authentication: Authentication): UserProfile =
        securityMapper.toUserProfile(securityQueryService.getUserProfile(authentication.credentials as String))
}
