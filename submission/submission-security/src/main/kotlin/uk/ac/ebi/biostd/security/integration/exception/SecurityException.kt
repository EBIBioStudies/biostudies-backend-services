package uk.ac.ebi.biostd.security.integration.exception

sealed class SecurityException(
    override val message: String,
    cause: Exception?,
) : RuntimeException(message, cause) {
    constructor(message: String) : this(message, null)
}

class LoginException : SecurityException("Invalid email address or password.")

class ActKeyNotFoundException : SecurityException("Could not find user with pending activation.")

class UserNotFoundByTokenException : SecurityException("Could not find an active session for the provided security token.")

class UserNotFoundByEmailException(
    email: String,
) : SecurityException("Could not find user with the provided email '$email'.")

class UserPendingRegistrationException(
    email: String,
) : SecurityException("Could not find user with '$email' and pending activation.")

class UserWithActivationKeyNotFoundException : SecurityException("Could not find an un-active user with the provided activation key.")

class UserAlreadyRegisteredException(
    email: String,
) : SecurityException("There is a user already registered with the email address '$email'.")

class UnauthorizedOperation(
    user: String,
) : SecurityException("The user '$user' is not allowed to perform this action")

class InvalidSseConfiguration(
    message: String,
) : SecurityException(message)

class InvalidCaptchaException : SecurityException("The Provided catch key is empty or incorrect.")
