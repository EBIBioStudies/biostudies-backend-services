package uk.ac.ebi.biostd.security.test

import uk.ac.ebi.biostd.api.security.ActivateByEmailRequest
import uk.ac.ebi.biostd.api.security.RegisterRequest
import uk.ac.ebi.biostd.api.security.ResetPasswordRequest
import uk.ac.ebi.biostd.api.security.RetryActivationRequest
import uk.ac.ebi.biostd.common.properties.StorageMode
import uk.ac.ebi.biostd.persistence.model.DbUser
import java.time.LocalDateTime

internal class SecurityTestEntities {
    companion object {
        const val USER_ID = 55L
        const val NAME = "BioStudies Developer"
        const val EMAIL = "biostudies-dev@ebi.ac.uk"
        const val ORCID = "0000-0002-1825-0097"
        const val PASSWORD = "abc123"
        const val INSTANCE_KEY = "12345"
        const val PATH = "/activate_url_path"
        const val CAPTCHA = "captcha-key"
        const val ADMIN_ID = 70L
        const val SECRET = "secret"

        val registrationRequest: RegisterRequest =
            RegisterRequest(NAME, EMAIL, PASSWORD, orcid = ORCID, captcha = CAPTCHA)

        val preRegisterRequest: RegisterRequest =
            RegisterRequest(
                name = NAME,
                email = EMAIL,
                password = PASSWORD,
                instanceKey = INSTANCE_KEY,
                captcha = CAPTCHA,
                path = PATH,
            )

        val resetPasswordRequest: ResetPasswordRequest =
            ResetPasswordRequest(
                email = EMAIL,
                instanceKey = INSTANCE_KEY,
                path = PATH,
                captcha = CAPTCHA,
            )

        val activateByEmailRequest: ActivateByEmailRequest =
            ActivateByEmailRequest(
                email = EMAIL,
                instanceKey = INSTANCE_KEY,
                path = PATH,
            )

        val retryActivation: RetryActivationRequest =
            RetryActivationRequest(
                email = EMAIL,
                instanceKey = INSTANCE_KEY,
                path = PATH,
            )

        val passwordDigest = ByteArray(0)
        val lastActivity: LocalDateTime = LocalDateTime.parse("2024-01-01T12:00:00")

        val simpleUser: DbUser =
            DbUser(
                id = USER_ID,
                email = EMAIL,
                fullName = NAME,
                secret = SECRET,
                storageMode = StorageMode.NFS,
                passwordDigest = passwordDigest,
                lastActivity = lastActivity,
            )

        val adminUser =
            DbUser(
                id = ADMIN_ID,
                email = EMAIL,
                fullName = NAME,
                secret = SECRET,
                storageMode = StorageMode.NFS,
                passwordDigest = passwordDigest,
                superuser = true,
                lastActivity = lastActivity,
            )
    }
}
