package uk.ac.ebi.biostd.security.web.exception

import org.springframework.http.HttpStatus.BAD_REQUEST
import org.springframework.http.HttpStatus.UNAUTHORIZED
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ControllerAdvice
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.ResponseBody
import uk.ac.ebi.biostd.errors.ValidationNode
import uk.ac.ebi.biostd.errors.ValidationNodeStatus.ERROR
import uk.ac.ebi.biostd.errors.ValidationTree
import uk.ac.ebi.biostd.errors.ValidationTreeStatus.FAIL
import uk.ac.ebi.biostd.security.integration.exception.ActKeyNotFoundException
import uk.ac.ebi.biostd.security.integration.exception.InvalidCaptchaException
import uk.ac.ebi.biostd.security.integration.exception.InvalidSseConfiguration
import uk.ac.ebi.biostd.security.integration.exception.LoginException
import uk.ac.ebi.biostd.security.integration.exception.SecurityException
import uk.ac.ebi.biostd.security.integration.exception.UnauthorizedOperation
import uk.ac.ebi.biostd.security.integration.exception.UserAlreadyRegisteredException
import uk.ac.ebi.biostd.security.integration.exception.UserNotFoundByEmailException
import uk.ac.ebi.biostd.security.integration.exception.UserNotFoundByTokenException
import uk.ac.ebi.biostd.security.integration.exception.UserPendingRegistrationException
import uk.ac.ebi.biostd.security.integration.exception.UserWithActivationKeyNotFoundException

@ControllerAdvice
class SecurityExceptionHandler {
    @ResponseBody
    @ExceptionHandler(value = [SecurityException::class])
    fun handle(exception: SecurityException): ResponseEntity<ValidationTree> =
        when (exception) {
            is LoginException,
            is UserNotFoundByEmailException,
            is UserNotFoundByTokenException,
            -> unauthorized(exception)

            is ActKeyNotFoundException,
            is UserPendingRegistrationException,
            is UserWithActivationKeyNotFoundException,
            is UserAlreadyRegisteredException,
            -> badRequest(exception)

            is UnauthorizedOperation -> unauthorized(exception)

            is InvalidSseConfiguration -> badRequest(exception)

            is InvalidCaptchaException -> badRequest(exception)
        }

    private fun unauthorized(exc: SecurityException) = ResponseEntity.status(UNAUTHORIZED).body(asValidationTree(exc))

    private fun badRequest(exc: SecurityException) = ResponseEntity.status(BAD_REQUEST).body(asValidationTree(exc))

    private fun asValidationTree(exc: SecurityException) = ValidationTree(FAIL, ValidationNode(ERROR, exc.message))
}
