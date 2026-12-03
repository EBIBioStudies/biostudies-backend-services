package uk.ac.ebi.biostd.security.service

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import mu.KotlinLogging
import org.springframework.transaction.annotation.Transactional
import uk.ac.ebi.biostd.api.security.ActivateByEmailRequest
import uk.ac.ebi.biostd.api.security.ChangePasswordRequest
import uk.ac.ebi.biostd.api.security.LoginRequest
import uk.ac.ebi.biostd.api.security.RegisterRequest
import uk.ac.ebi.biostd.api.security.ResetPasswordRequest
import uk.ac.ebi.biostd.api.security.RetryActivationRequest
import uk.ac.ebi.biostd.client.cluster.api.ClusterClient
import uk.ac.ebi.biostd.client.cluster.model.DataMoverQueue
import uk.ac.ebi.biostd.client.cluster.model.JobSpec
import uk.ac.ebi.biostd.common.properties.SecurityProperties
import uk.ac.ebi.biostd.common.properties.StorageMode
import uk.ac.ebi.biostd.coroutines.FOREVER
import uk.ac.ebi.biostd.events.service.EventsPublisherService
import uk.ac.ebi.biostd.extended.events.SecurityNotification
import uk.ac.ebi.biostd.extended.events.SecurityNotificationType.ACTIVATION
import uk.ac.ebi.biostd.extended.events.SecurityNotificationType.ACTIVATION_BY_EMAIL
import uk.ac.ebi.biostd.extended.events.SecurityNotificationType.PASSWORD_RESET
import uk.ac.ebi.biostd.extended.events.UrgentNotification
import uk.ac.ebi.biostd.io.FileUtils
import uk.ac.ebi.biostd.io.RWXRWX___
import uk.ac.ebi.biostd.io.RWX__X___
import uk.ac.ebi.biostd.model.MigrateHomeOptions
import uk.ac.ebi.biostd.model.User
import uk.ac.ebi.biostd.persistence.model.DbUser
import uk.ac.ebi.biostd.persistence.repositories.UserDataRepository
import uk.ac.ebi.biostd.security.integration.components.ISecurityService
import uk.ac.ebi.biostd.security.integration.components.SecurityQueryService
import uk.ac.ebi.biostd.security.integration.exception.ActKeyNotFoundException
import uk.ac.ebi.biostd.security.integration.exception.LoginException
import uk.ac.ebi.biostd.security.integration.exception.UserAlreadyRegisteredException
import uk.ac.ebi.biostd.security.integration.exception.UserNotFoundByEmailException
import uk.ac.ebi.biostd.security.integration.exception.UserPendingRegistrationException
import uk.ac.ebi.biostd.security.integration.model.api.FtpUserFolder
import uk.ac.ebi.biostd.security.integration.model.api.NfsUserFolder
import uk.ac.ebi.biostd.security.integration.model.api.SecurityUser
import uk.ac.ebi.biostd.security.integration.model.api.UserInfo
import uk.ac.ebi.biostd.security.persistence.getByActivationKey
import uk.ac.ebi.biostd.security.persistence.getInactiveByActivationKey
import uk.ac.ebi.biostd.security.persistence.getInactiveByEmail
import uk.ac.ebi.biostd.security.util.SecurityUtil
import java.nio.file.Path
import java.time.Duration
import kotlin.io.path.absolutePathString
import kotlin.time.Duration.Companion.seconds

private val logger = KotlinLogging.logger {}

@Suppress("TooManyFunctions", "LongParameterList")
@Transactional
open class SecurityService(
    private val userRepository: UserDataRepository,
    private val securityUtil: SecurityUtil,
    private val props: SecurityProperties,
    private val profileService: ProfileService,
    private val captchaVerifier: CaptchaVerifier,
    private val eventsPublisherService: EventsPublisherService,
    private val securityQueryService: SecurityQueryService,
    private val clusterClient: ClusterClient,
) : ISecurityService {
    override fun login(request: LoginRequest): UserInfo {
        val login = request.login
        val user = userRepository.findByLoginOrEmailAndActive(login, login, true) ?: throw LoginException()
        require(securityUtil.checkPassword(user.passwordDigest, request.password)) { throw LoginException() }
        return profileService.getUserProfile(user, securityUtil.createToken(user))
    }

    override fun logout(authToken: String) {
        securityUtil.invalidateToken(authToken)
    }

    override suspend fun registerUser(request: RegisterRequest): SecurityUser {
        if (props.checkCaptcha) captchaVerifier.verifyCaptcha(request.captcha)
        val userExists = withContext(Dispatchers.IO) { userRepository.existsByEmail(request.email) }
        val user =
            when {
                userExists -> throw UserAlreadyRegisteredException(request.email)
                props.requireActivation -> register(request)
                else -> activate(asUser(request))
            }

        createMagicFolder(user)
        return user
    }

    override suspend fun activate(activationKey: String) {
        val user = userRepository.getInactiveByActivationKey(activationKey)
        activate(user)
    }

    override fun generateActivationKey(request: ActivateByEmailRequest) {
        val (email, instanceKey, path) = request
        val user = userRepository.getInactiveByEmail(email)

        val activationKey = user.activationKey ?: throw ActKeyNotFoundException()
        val activationUrl = securityUtil.getActivationUrl(instanceKey, path, activationKey)
        val notification = SecurityNotification(email, user.fullName, activationKey, activationUrl, ACTIVATION_BY_EMAIL)
        eventsPublisherService.securityNotification(notification)
    }

    override fun retryRegistration(request: RetryActivationRequest) {
        val user =
            userRepository.findByEmailAndActive(request.email, false)
                ?: throw UserPendingRegistrationException(request.email)
        register(user, request.instanceKey, request.path)
    }

    override suspend fun changePassword(request: ChangePasswordRequest): User {
        val user = userRepository.getByActivationKey(request.activationKey)
        return setPassword(user, request.password)
    }

    override fun resetPassword(request: ResetPasswordRequest) {
        if (props.checkCaptcha) captchaVerifier.verifyCaptcha(request.captcha)
        resetNotification(request.email, request.instanceKey, request.path)
    }

    @Transactional
    override suspend fun updateMagicFolder(
        email: String,
        migrateOptions: MigrateHomeOptions,
    ) {
        val stats = securityQueryService.getUserFolderStats(email)
        if (migrateOptions.onlyIfEmptyFolder && stats.totalFiles > 0) error("$email is not empty and can not be migrated")
        updateMagicFolder(
            email,
            StorageMode.valueOf(migrateOptions.storageMode),
            migrateOptions.copyFilesSinceDays,
        )
    }

    private suspend fun updateMagicFolder(
        email: String,
        storageMode: StorageMode,
        days: Int,
    ): Unit =
        withContext(Dispatchers.IO) {
            val user = userRepository.findByEmail(email) ?: throw UserNotFoundByEmailException(email)
            if (user.storageMode == storageMode) error("User '$email' Storage is already $storageMode")

            val source = profileService.asSecurityUser(user)
            val target = profileService.asSecurityUser(user.apply { this.storageMode = storageMode })

            createMagicFolder(target)
            userRepository.save(user)
            copyFilesClusterJob(source.userFolder.path, target.userFolder.path, days)
        }

    private fun setPassword(
        user: DbUser,
        password: String,
    ): User {
        user.passwordDigest = securityUtil.getPasswordDigest(password)
        user.active = true
        user.activationKey = null

        val updatedPassword = userRepository.save(user)
        return profileService.asSecurityUser(updatedPassword).asUser()
    }

    private fun resetNotification(
        email: String,
        instanceKey: String,
        path: String,
    ) {
        val user = userRepository.findByEmail(email) ?: throw UserNotFoundByEmailException(email)
        val key = securityUtil.newKey()
        userRepository.save(user.apply { activationKey = key })

        val resetUrl = securityUtil.getActivationUrl(instanceKey, path, key)
        val resetNotification = SecurityNotification(user.email, user.fullName, key, resetUrl, PASSWORD_RESET)

        eventsPublisherService.securityNotification(resetNotification)
    }

    private fun register(request: RegisterRequest): SecurityUser {
        val instanceKey = checkNotNull(request.instanceKey) { "Instance key can not be null when activation" }
        val activationPath = checkNotNull(request.path) { "Activation path can not be null" }
        return register(asUser(request), instanceKey, activationPath)
    }

    private fun register(
        user: DbUser,
        instanceKey: String,
        activationPath: String,
    ): SecurityUser {
        val dbUser = registerUser(user, instanceKey, activationPath)
        return profileService.asSecurityUser(dbUser)
    }

    private fun registerUser(
        user: DbUser,
        instanceKey: String,
        activationPath: String,
    ): DbUser {
        val key = securityUtil.newKey()
        val saved = userRepository.save(user.apply { user.activationKey = key })
        val activationUrl = securityUtil.getActivationUrl(instanceKey, activationPath, key)
        val notification = SecurityNotification(saved.email, saved.fullName, key, activationUrl, ACTIVATION)
        eventsPublisherService.securityNotification(notification)
        return saved
    }

    private suspend fun activate(toActivate: DbUser): SecurityUser =
        withContext(Dispatchers.IO) {
            toActivate.activationKey = null
            toActivate.active = true
            val dbUser = userRepository.save(toActivate)
            val securityUser = profileService.asSecurityUser(dbUser)
            securityUser
        }

    private suspend fun createMagicFolder(user: SecurityUser) {
        when (user.userFolder) {
            is FtpUserFolder -> createFtpMagicFolder(user.email, user.userFolder)
            is NfsUserFolder -> createNfsMagicFolder(user.email, user.userFolder)
        }
    }

    private suspend fun createFtpMagicFolder(
        email: String,
        ftpFolder: FtpUserFolder,
    ) {
        createClusterFolder(email, ftpFolder.path.parent, UNIX_RWX__X___)
        createClusterFolder(email, ftpFolder.path, UNIX_RWXRWX___)
    }

    private suspend fun createClusterFolder(
        email: String,
        path: Path,
        permissions: Int,
    ) {
        val folderPath = path.absolutePathString()
        val createCommand = "mkdir -p $folderPath"
        val permissionsCommand = "chmod $permissions $folderPath"
        val changeGroupCommand = "find $folderPath -group biostudies -prune -o -exec chgrp biostudies {} +"

        val command = "$createCommand && $permissionsCommand && $changeGroupCommand"
        val job = JobSpec(queue = DataMoverQueue, command = command)

        logger.info { "Started creating the cluster FTP folder for user $email at $path" }
        runCatching {
            clusterClient.triggerJobSync(job, checkJobInterval = 2.seconds, maxDuration = FOREVER)
        }.onFailure { onError(email, path, it) }
        logger.info { "Finished creating the cluster FTP folder for user $email at $path" }
    }

    private fun onError(
        email: String,
        path: Path,
        error: Throwable,
    ) {
        val errorMessage = "Error creating the cluster FTP folder for user $email at $path"
        logger.error { errorMessage }
        val notification =
            UrgentNotification(
                subject = "User Folder Creation Failure",
                content = "$errorMessage. With error: ${error.message ?: error.localizedMessage}.",
            )
        eventsPublisherService.urgentNotification(notification)
    }

    private suspend fun copyFilesClusterJob(
        source: Path,
        target: Path,
        days: Int,
    ) {
        val command =
            """
            rsync -av \
            --files-from=<(find $source -type f -mtime -$days | sed "s|^$source/||") $source $target \
            && echo "rsync exit code: 0" || echo "rsync exit code: $?" \\
            && chgrp -R biostudies $target
            """.trimIndent()

        logger.debug { "Migrating with command '$command'" }
        val jobSpec =
            JobSpec(
                queue = DataMoverQueue,
                command = command,
                minutes = Duration.ofDays(1).toMinutes().toInt(),
            )

        logger.info { "Started copying files to the cluster FTP folder $target from $source" }
        clusterClient.triggerJobSync(jobSpec)
        logger.info { "Finished copying files to the cluster FTP folder $target from $source" }
    }

    private fun createNfsMagicFolder(
        email: String,
        nfsFolder: NfsUserFolder,
    ) {
        val link = symLinkPath(email)
        FileUtils.getOrCreateFolder(nfsFolder.path.parent, RWX__X___)
        FileUtils.getOrCreateFolder(nfsFolder.path, RWXRWX___)
        FileUtils.createSymbolicLink(link, nfsFolder.path, RWXRWX___)
    }

    private fun symLinkPath(userEmail: String): Path {
        val name = Path.of(userEmail)
        require(name.fileName?.toString() == userEmail && userEmail !in setOf("", ".", "..")) {
            "The email must be a single filename component"
        }
        val root = Path.of(props.filesProperties.magicDirPath).toAbsolutePath().normalize()
        val link = root.resolve(userEmail.take(1).lowercase()).resolve(name).normalize()
        if (link.startsWith(root)) return link
        throw IllegalArgumentException("The account symlink path escapes the configured directory")
    }

    private fun asUser(rqt: RegisterRequest): DbUser {
        val email = rqt.email.lowercase()
        val storageMode = rqt.storageMode?.let { StorageMode.valueOf(it) } ?: props.filesProperties.defaultMode
        if (storageMode == StorageMode.NFS) symLinkPath(email)

        return DbUser(
            email = email,
            fullName = rqt.name,
            orcid = rqt.orcid,
            secret = securityUtil.newKey(),
            notificationsEnabled = rqt.notificationsEnabled,
            storageMode = storageMode,
            passwordDigest = securityUtil.getPasswordDigest(rqt.password),
        )
    }

    companion object {
        internal const val UNIX_RWX__X___ = 710
        internal const val UNIX_RWXRWX___ = 770
    }
}
