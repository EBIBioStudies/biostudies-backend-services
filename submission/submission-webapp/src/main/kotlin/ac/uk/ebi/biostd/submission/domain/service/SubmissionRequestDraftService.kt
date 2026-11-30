package ac.uk.ebi.biostd.submission.domain.service

import kotlinx.coroutines.flow.Flow
import mu.KotlinLogging
import uk.ac.ebi.biostd.extended.mapping.to.ToSubmissionMapper
import uk.ac.ebi.biostd.integration.SerializationService
import uk.ac.ebi.biostd.integration.SubFormat.JsonFormat.JsonPretty
import uk.ac.ebi.biostd.model.RequestStatus.DRAFT
import uk.ac.ebi.biostd.model.extensions.attachTo
import uk.ac.ebi.biostd.persistence.common.exception.ConcurrentRequestDraftException
import uk.ac.ebi.biostd.persistence.common.model.SubmissionRequest
import uk.ac.ebi.biostd.persistence.common.request.PageRequest
import uk.ac.ebi.biostd.persistence.common.service.SubmissionPersistenceQueryService
import uk.ac.ebi.biostd.persistence.common.service.SubmissionPersistenceService
import uk.ac.ebi.biostd.persistence.common.service.SubmissionRequestPersistenceService
import uk.ac.ebi.biostd.security.integration.components.IUserPrivilegesService
import uk.ac.ebi.biostd.submission.exceptions.UserCanNotUpdateSubmit
import uk.ac.ebi.biostd.submission.service.AccNoService
import java.time.Instant
import java.time.ZoneOffset.UTC

private val logger = KotlinLogging.logger {}

@Suppress("LongParameterList", "TooManyFunctions")
class SubmissionRequestDraftService(
    private val toSubmissionMapper: ToSubmissionMapper,
    private val serializationService: SerializationService,
    private val userPrivilegesService: IUserPrivilegesService,
    private val submissionQueryService: SubmissionPersistenceQueryService,
    private val submissionPersistenceService: SubmissionPersistenceService,
    private val requestService: SubmissionRequestPersistenceService,
    private val accNoService: AccNoService,
) {
    suspend fun findActiveRequestDrafts(
        owner: String,
        pageRequest: PageRequest = PageRequest(),
    ): Flow<SubmissionRequest> = requestService.findRequestDrafts(owner, pageRequest)

    suspend fun hasProcessingRequest(accNo: String): Boolean = requestService.hasProcessingRequest(accNo)

    suspend fun getOrCreateRequestDraftFromSubmission(
        accNo: String,
        owner: String,
    ): SubmissionRequest =
        requestService.findEditableRequest(accNo, owner)
            ?: createRequestDraftFromSubmission(accNo, owner)

    suspend fun getRequestDraft(
        accNo: String,
        owner: String,
    ): SubmissionRequest = requestService.getEditableRequest(accNo, owner)

    suspend fun deleteRequestDraft(
        accNo: String,
        owner: String,
    ) {
        requestService.deleteRequestDraft(accNo, owner)
        logger.info { "$accNo $owner Draft with key '$accNo' DELETED for user '$owner'" }
    }

    suspend fun updateRequestDraft(
        accNo: String,
        owner: String,
        draft: String,
    ): SubmissionRequest {
        require(requestService.hasProcessingRequest(accNo).not()) { throw ConcurrentRequestDraftException(accNo) }

        val requestDraft = getOrCreateRequestDraftFromSubmission(accNo, owner)
        val modificationTime = Instant.now()

        requestService.updateRequestDraft(requestDraft.accNo, owner, draft, modificationTime)
        logger.debug { "$accNo $owner Draft with key '$accNo' UPDATED for user '$owner'" }

        return requestDraft.copy(draft = draft, modificationTime = modificationTime.atOffset(UTC))
    }

    suspend fun createRequestDraft(
        draft: String,
        user: String,
        attachTo: String?,
    ): SubmissionRequest {
        val accNo = accNoService.calculateAccNo(attachTo, user)
        return saveRequest(draft, user, accNo.toString(), true)
    }

    /**
     * Create or update active request by accession number. Note that as user may have at max one active request if
     * one is found it is updated otherwise a new request is created.
     */
    public suspend fun createOrUpdateActiveRequestByAccNo(
        draft: String,
        owner: String,
        accNo: String,
        attachTo: String?,
    ): SubmissionRequest {
        accNoService.checkAccess(accNo, owner, attachTo)
        val activeDraft = requestService.findEditableRequest(accNo, owner)
        return when (activeDraft) {
            null -> saveRequest(draft, owner, accNo, false)
            else -> {
                requestService.updateRequestDraft(accNo, owner, draft, Instant.now())
                requestService.getEditableRequest(accNo, owner)
            }
        }
    }

    private suspend fun saveRequest(
        draft: String,
        owner: String,
        accNo: String,
        newSubmission: Boolean,
    ): SubmissionRequest {
        val creationTime = Instant.now()
        val request =
            SubmissionRequest(
                accNo = accNo,
                version = submissionPersistenceService.getNextVersion(accNo),
                owner = owner,
                newSubmission = newSubmission,
                draft = draft,
                status = DRAFT,
                creationTime = creationTime.atOffset(UTC),
                modificationTime = creationTime.atOffset(UTC),
            )
        requestService.saveRequest(request)
        return request
    }

    private suspend fun createRequestDraftFromSubmission(
        accNo: String,
        owner: String,
    ): SubmissionRequest {
        require(userPrivilegesService.canResubmit(owner, accNo)) { throw UserCanNotUpdateSubmit(accNo, owner) }
        require(requestService.hasProcessingRequest(accNo).not()) { throw ConcurrentRequestDraftException(accNo) }

        val current = submissionQueryService.getExtByAccNo(accNo)
        val submission = toSubmissionMapper.toSimpleSubmission(current)
        val draft = serializationService.serializeSubmission(submission, JsonPretty)
        return createOrUpdateActiveRequestByAccNo(draft, owner, accNo, submission.attachTo)
    }
}
