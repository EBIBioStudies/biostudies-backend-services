package uk.ac.ebi.biostd.security.web

import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import uk.ac.ebi.biostd.extended.model.ExtUser
import uk.ac.ebi.biostd.security.domain.service.ExtUserService

@RestController
@RequestMapping("/security/users")
class UserAdminResource(
    private val extUserService: ExtUserService,
) {
    @GetMapping("/extended/{email:.*}")
    fun getExtUser(
        @PathVariable email: String,
    ): ExtUser = extUserService.getExtUser(email)
}
