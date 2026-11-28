package uk.ac.ebi.biostd.persistence.integration.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import uk.ac.ebi.biostd.persistence.common.service.PersistenceService
import uk.ac.ebi.biostd.persistence.common.service.SubmissionPersistenceQueryService
import uk.ac.ebi.biostd.persistence.common.service.TransferLogDataService
import uk.ac.ebi.biostd.persistence.common.service.UserPermissionsService
import uk.ac.ebi.biostd.persistence.integration.services.SqlPersistenceService
import uk.ac.ebi.biostd.persistence.integration.services.TransferLogSqlDataService
import uk.ac.ebi.biostd.persistence.integration.services.UserSqlPermissionsService
import uk.ac.ebi.biostd.persistence.repositories.AccessPermissionRepository
import uk.ac.ebi.biostd.persistence.repositories.AccessTagDataRepo
import uk.ac.ebi.biostd.persistence.repositories.JdbcLockExecutor
import uk.ac.ebi.biostd.persistence.repositories.LockExecutor
import uk.ac.ebi.biostd.persistence.repositories.SequenceDataRepository
import uk.ac.ebi.biostd.persistence.repositories.TransferLogDataRepository

@Configuration
@Import(JpaRepositoryConfig::class)
@Suppress("TooManyFunctions", "LongParameterList")
open class SqlPersistenceConfig {
    @Bean
    internal open fun lockExecutor(namedParameterJdbcTemplate: NamedParameterJdbcTemplate): LockExecutor =
        JdbcLockExecutor(namedParameterJdbcTemplate)

    @Bean
    internal open fun sqlPersistenceService(
        sequenceRepository: SequenceDataRepository,
        accessTagsDataRepository: AccessTagDataRepo,
        lockExecutor: LockExecutor,
        submissionPersistenceQueryService: SubmissionPersistenceQueryService,
    ): PersistenceService =
        SqlPersistenceService(
            sequenceRepository,
            accessTagsDataRepository,
            lockExecutor,
            submissionPersistenceQueryService,
        )

    @Bean
    internal open fun userPermissionsService(permissionRepo: AccessPermissionRepository): UserPermissionsService =
        UserSqlPermissionsService(permissionRepo)

    @Bean
    internal open fun transferLogDataService(transferLogRepository: TransferLogDataRepository): TransferLogDataService =
        TransferLogSqlDataService(transferLogRepository)
}
