package uk.ac.ebi.biostd.security.persistence

import uk.ac.ebi.biostd.persistence.model.DbUser
import uk.ac.ebi.biostd.persistence.repositories.UserDataRepository
import uk.ac.ebi.biostd.security.integration.exception.UserNotFoundByEmailException
import uk.ac.ebi.biostd.security.integration.exception.UserWithActivationKeyNotFoundException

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
