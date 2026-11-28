package uk.ac.ebi.biostd.persistence.repositories

import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.EntityGraph.EntityGraphType.LOAD
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import uk.ac.ebi.biostd.persistence.common.model.AccessType
import uk.ac.ebi.biostd.persistence.common.model.TransferOperation
import uk.ac.ebi.biostd.persistence.model.DbAccessPermission
import uk.ac.ebi.biostd.persistence.model.DbAccessTag
import uk.ac.ebi.biostd.persistence.model.DbSecurityToken
import uk.ac.ebi.biostd.persistence.model.DbSequence
import uk.ac.ebi.biostd.persistence.model.DbSubmissionRT
import uk.ac.ebi.biostd.persistence.model.DbTag
import uk.ac.ebi.biostd.persistence.model.DbTransferLog
import uk.ac.ebi.biostd.persistence.model.DbUser
import uk.ac.ebi.biostd.persistence.model.DbUserGroup
import uk.ac.ebi.biostd.persistence.model.USER_DATA_GRAPH
import java.time.LocalDateTime

interface AccessTagDataRepo : JpaRepository<DbAccessTag, Long> {
    fun findByName(name: String): DbAccessTag?

    fun existsByName(name: String): Boolean
}

interface TagDataRepository : JpaRepository<DbTag, Long>

interface SequenceDataRepository : JpaRepository<DbSequence, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    fun findByPrefix(prefix: String): DbSequence?

    fun existsByPrefix(prefix: String): Boolean
}

@Suppress("TooManyFunctions")
interface UserDataRepository : JpaRepository<DbUser, Long> {
    fun findByLoginOrEmailAndActive(
        login: String,
        email: String,
        active: Boolean,
    ): DbUser?

    fun getByEmail(userEmail: String): DbUser

    fun existsByEmail(email: String): Boolean

    fun existsByEmailAndActive(
        email: String,
        active: Boolean,
    ): Boolean

    fun findByActivationKeyAndActive(
        key: String,
        active: Boolean,
    ): DbUser?

    fun findByActivationKey(key: String): DbUser?

    fun findByEmailAndActive(
        email: String,
        active: Boolean,
    ): DbUser?

    @Query("SELECT u.email FROM DbUser u WHERE u.active = true AND u.lastActivity BETWEEN :start AND :end")
    fun findAllByLastActivityIsBetweenAndActive(
        start: LocalDateTime,
        end: LocalDateTime,
    ): List<String>

    @EntityGraph(value = USER_DATA_GRAPH, type = LOAD)
    fun findByEmail(email: String): DbUser?

    @EntityGraph(value = USER_DATA_GRAPH, type = LOAD)
    fun readByEmail(userEmail: String): DbUser
}

interface TokenDataRepository : JpaRepository<DbSecurityToken, String>

interface TransferLogDataRepository : JpaRepository<DbTransferLog, Long> {
    fun findFirstBySourceEmailAndTargetEmailAndOperationOrderByTimestampDesc(
        sourceEmail: String,
        targetEmail: String,
        operation: TransferOperation,
    ): DbTransferLog?
}

interface UserGroupDataRepository : JpaRepository<DbUserGroup, Long> {
    fun findByName(groupName: String): DbUserGroup?
}

interface AccessPermissionRepository : JpaRepository<DbAccessPermission, Long> {
    fun findAllByUserEmail(email: String): List<DbAccessPermission>

    fun findAllByUserEmailAndAccessType(
        email: String,
        accessType: AccessType,
    ): List<DbAccessPermission>

    fun existsByUserEmailAndAccessTypeAndAccessTagName(
        user: String,
        type: AccessType,
        accessTag: String,
    ): Boolean

    fun deleteByUserEmailAndAccessTypeAndAccessTagName(
        user: String,
        type: AccessType,
        accessTag: String,
    )
}

interface SubmissionRtRepository : JpaRepository<DbSubmissionRT, Long> {
    fun findByAccNo(accNo: String): DbSubmissionRT?

    fun getByAccNo(accNo: String): DbSubmissionRT
}
