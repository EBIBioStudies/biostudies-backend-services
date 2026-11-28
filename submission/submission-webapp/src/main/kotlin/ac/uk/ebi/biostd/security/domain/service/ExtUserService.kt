package ac.uk.ebi.biostd.security.domain.service

import ebi.ac.uk.security.integration.exception.UserNotFoundByEmailException
import uk.ac.ebi.biostd.extended.model.ExtUser
import uk.ac.ebi.biostd.persistence.model.DbUser
import uk.ac.ebi.biostd.persistence.repositories.UserDataRepository

class ExtUserService(private val userDataRepository: UserDataRepository) {
    fun getExtUser(email: String): ExtUser = toExtUser(userDataRepository.findByEmail(email) ?: throw UserNotFoundByEmailException(email))

    private fun toExtUser(user: DbUser) =
        ExtUser(
            email = user.email,
            fullName = user.fullName,
            login = user.login,
            notificationsEnabled = user.notificationsEnabled,
        )
}
