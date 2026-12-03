package uk.ac.ebi.biostd.security.integration.components

import uk.ac.ebi.biostd.persistence.common.model.AccessType

@Suppress("TooManyFunctions")
interface IUserPrivilegesService {
    suspend fun canProvideAccNo(
        submitter: String,
        collection: String,
    ): Boolean

    fun canSubmitCollections(email: String): Boolean

    fun allowedCollections(
        email: String,
        accessType: AccessType,
    ): List<String>

    suspend fun canResubmit(
        submitter: String,
        accNo: String,
    ): Boolean

    suspend fun canSubmitToCollection(
        submitter: String,
        collection: String,
    ): Boolean

    suspend fun canDelete(
        submitter: String,
        accNo: String,
    ): Boolean

    suspend fun canDeleteFiles(
        submitter: String,
        accNo: String,
    ): Boolean

    fun canSubmitExtended(submitter: String): Boolean

    fun canRelease(email: String): Boolean

    /**
     * Permission to indicate the given user is able to release in the past, make a submission private or change a
     * public study release date.
     */
    fun canUpdateReleaseDate(
        email: String,
        collection: String?,
    ): Boolean

    suspend fun canTransferSubmission(
        email: String,
        accNo: String,
    ): Boolean

    suspend fun canSkipFilesValidation(
        email: String,
        accNo: String,
    ): Boolean

    suspend fun canGrantPermissions(
        user: String,
        accessTag: String,
    ): Boolean

    suspend fun canRevokePermissions(
        user: String,
        accessTag: String,
    ): Boolean
}
