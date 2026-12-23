package uk.ac.ebi.biostd.security.web

import jakarta.validation.Valid
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import uk.ac.ebi.biostd.api.security.ActivateByEmailRequest
import uk.ac.ebi.biostd.api.security.CheckUserRequest
import uk.ac.ebi.biostd.model.constants.APPLICATION_JSON
import uk.ac.ebi.biostd.security.integration.components.ISecurityService
import uk.ac.ebi.biostd.security.integration.components.SecurityQueryService
import uk.ac.ebi.biostd.security.integration.model.api.SecurityUser

@RestController
@RequestMapping("/internal/auth", produces = [APPLICATION_JSON])
class SecurityInternalResource(
    private val securityService: ISecurityService,
    private val securityQueryService: SecurityQueryService,
) {
    @PostMapping("/activate")
    fun activate(
        @RequestBody request: ActivateByEmailRequest,
    ): Unit = securityService.generateActivationKey(request)

    @PostMapping("/check-registration")
    fun checkUser(
        @Valid @RequestBody register: CheckUserRequest,
    ): SecurityUser = securityQueryService.getOrCreateInactive(register.userEmail, register.userName)
}
