package ebi.ac.uk.security.persistence

import ebi.ac.uk.security.integration.exception.UserNotFoundByEmailException
import ebi.ac.uk.security.integration.exception.UserWithActivationKeyNotFoundException
import uk.ac.ebi.biostd.persistence.model.DbUser
import uk.ac.ebi.biostd.persistence.repositories.UserDataRepository

fun UserDataRepository.getInactiveByEmail(email: String): DbUser =
    findByEmailAndActive(email, false)
        ?: throw UserNotFoundByEmailException(email)

fun UserDataRepository.getInactiveByActivationKey(key: String): DbUser =
    findByActivationKeyAndActive(key, false)
        ?: throw UserWithActivationKeyNotFoundException()

fun UserDataRepository.getActiveByEmail(email: String): DbUser =
    findByEmailAndActive(email, true)
        ?: throw UserNotFoundByEmailException(email)

fun UserDataRepository.getByActivationKey(key: String): DbUser =
    findByActivationKey(key)
        ?: throw UserWithActivationKeyNotFoundException()
