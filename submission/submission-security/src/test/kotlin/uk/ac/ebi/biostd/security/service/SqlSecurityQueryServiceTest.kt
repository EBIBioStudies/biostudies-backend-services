package uk.ac.ebi.biostd.security.service

import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.impl.annotations.MockK
import io.mockk.junit5.MockKExtension
import io.mockk.slot
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.extension.ExtendWith
import uk.ac.ebi.biostd.common.properties.FilesProperties
import uk.ac.ebi.biostd.common.properties.SecurityProperties
import uk.ac.ebi.biostd.common.properties.StorageMode
import uk.ac.ebi.biostd.persistence.model.DbUser
import uk.ac.ebi.biostd.persistence.repositories.UserDataRepository
import uk.ac.ebi.biostd.security.integration.exception.UserNotFoundByEmailException
import uk.ac.ebi.biostd.security.integration.exception.UserNotFoundByTokenException
import uk.ac.ebi.biostd.security.integration.model.api.SecurityUser
import uk.ac.ebi.biostd.security.integration.model.api.UserInfo
import uk.ac.ebi.biostd.security.util.SecurityUtil
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit.SECONDS

@ExtendWith(MockKExtension::class)
class SqlSecurityQueryServiceTest(
    @param:MockK private val dbUser: DbUser,
    @param:MockK private val userInfo: UserInfo,
    @param:MockK private val securityUser: SecurityUser,
    @param:MockK private val securityUtil: SecurityUtil,
    @param:MockK private val profileService: ProfileService,
    @param:MockK private val userRepository: UserDataRepository,
    @param:MockK private val securityProperties: SecurityProperties,
) {
    private val testInstance =
        SqlSecurityQueryService(securityUtil, profileService, userRepository, securityProperties)

    @AfterEach
    fun afterEach() = clearAllMocks()

    @Test
    fun `user exist by email`() {
        every { userRepository.existsByEmailAndActive("user@test.org", active = true) } returns true

        assertThat(testInstance.existsByEmail("user@test.org")).isTrue
        verify(exactly = 1) { userRepository.existsByEmailAndActive("user@test.org", active = true) }
    }

    @Test
    fun `user does not exist by email`() {
        every { userRepository.existsByEmailAndActive("user@test.org", active = true) } returns false

        assertThat(testInstance.existsByEmail("user@test.org")).isFalse
        verify(exactly = 1) { userRepository.existsByEmailAndActive("user@test.org", active = true) }
    }

    @Test
    fun `get user`() {
        every { profileService.asSecurityUser(dbUser) } returns securityUser
        every { userRepository.findByEmail("user@test.org") } returns dbUser

        assertThat(testInstance.getUser("user@test.org")).isEqualTo(securityUser)
    }

    @Test
    fun `get non existing user`() {
        every { userRepository.findByEmail("user@test.org") } returns null

        val err = assertThrows<UserNotFoundByEmailException> { testInstance.getUser("user@test.org") }
        assertThat(err.message).isEqualTo("Could not find user with the provided email 'user@test.org'.")
    }

    @Test
    fun `get user profile`() {
        val lastActivity = LocalDateTime.now().minusSeconds(1).truncatedTo(SECONDS)
        val dbUser =
            DbUser(
                email = "user@test.org",
                fullName = "User",
                secret = "secret",
                passwordDigest = ByteArray(0),
                storageMode = StorageMode.NFS,
                lastActivity = lastActivity,
            )

        every { userRepository.save(dbUser) } returns dbUser
        every { securityUtil.checkToken("the-token") } returns dbUser
        every { profileService.getUserProfile(dbUser, "the-token") } returns userInfo

        assertThat(testInstance.getUserProfile("the-token")).isEqualTo(userInfo)
        assertThat(dbUser.lastActivity.truncatedTo(SECONDS)).isBetween(lastActivity, lastActivity.plusSeconds(10))
        verify(exactly = 1) { userRepository.save(dbUser) }
    }

    @Test
    fun `get non existing user profile`() {
        every { securityUtil.checkToken("the-token") } returns null

        val err = assertThrows<UserNotFoundByTokenException> { testInstance.getUserProfile("the-token") }
        assertThat(err.message).isEqualTo("Could not find an active session for the provided security token.")
    }

    @Test
    fun `get or create when the user exists`(
        @MockK dbUser: DbUser,
        @MockK securityUser: SecurityUser,
    ) {
        every { profileService.asSecurityUser(dbUser) } returns securityUser
        every { userRepository.findByEmail("user@test.org") } returns dbUser

        assertThat(testInstance.getOrCreateInactive("user@test.org", "Test User")).isEqualTo(securityUser)
    }

    @Test
    fun `get or create when the user does not exist`(
        @MockK dbUser: DbUser,
        @MockK securityUser: SecurityUser,
        @MockK fileProperties: FilesProperties,
    ) {
        val dbUserSlot = slot<DbUser>()
        every { securityProperties.filesProperties } returns fileProperties
        every { fileProperties.defaultMode } returns StorageMode.NFS
        every { securityUtil.newKey() } returns "a-new-key"
        every { userRepository.save(capture(dbUserSlot)) } returns dbUser
        every { profileService.asSecurityUser(dbUser) } returns securityUser
        every { userRepository.findByEmail("user@test.org") } returns null

        assertThat(testInstance.getOrCreateInactive("user@test.org", "Test User")).isEqualTo(securityUser)
        verifyInactiveUserCreation(dbUserSlot.captured)
    }

    @Test
    fun `get or register when the user exists`() {
        every { profileService.asSecurityUser(dbUser) } returns securityUser
        every { userRepository.findByEmail("user@test.org") } returns dbUser

        assertThat(testInstance.getOrCreateInactive("user@test.org", "Test User")).isEqualTo(securityUser)
    }

    private fun verifyInactiveUserCreation(dbUser: DbUser) {
        assertThat(dbUser.email).isEqualTo("user@test.org")
        assertThat(dbUser.fullName).isEqualTo("Test User")
        assertThat(dbUser.secret).isEqualTo("a-new-key")
        assertThat(dbUser.activationKey).isEqualTo("a-new-key")
        assertThat(dbUser.passwordDigest).isEmpty()
        assertThat(dbUser.active).isFalse
        assertThat(dbUser.notificationsEnabled).isFalse
        verify(exactly = 1) { userRepository.save(dbUser) }
    }
}
