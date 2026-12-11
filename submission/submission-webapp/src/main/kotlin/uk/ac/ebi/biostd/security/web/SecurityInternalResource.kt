package uk.ac.ebi.biostd.security.web

import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import uk.ac.ebi.biostd.api.security.ActivateByEmailRequest
import uk.ac.ebi.biostd.model.constants.APPLICATION_JSON
import uk.ac.ebi.biostd.security.integration.components.ISecurityService

@RestController
@RequestMapping("/internal/auth", produces = [APPLICATION_JSON])
class SecurityInternalResource(
    private val securityService: ISecurityService,
) {
    @PostMapping("/activate")
    fun activate(
        @RequestBody request: ActivateByEmailRequest,
    ): Unit = securityService.generateActivationKey(request)
}
