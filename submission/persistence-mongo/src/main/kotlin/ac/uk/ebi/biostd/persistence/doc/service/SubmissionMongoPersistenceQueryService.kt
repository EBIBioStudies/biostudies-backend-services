package ac.uk.ebi.biostd.persistence.doc.service

import ac.uk.ebi.biostd.persistence.doc.db.data.SubmissionDocDataRepository
import ac.uk.ebi.biostd.persistence.doc.db.data.SubmissionRequestDocDataRepository
import ac.uk.ebi.biostd.persistence.doc.db.reactive.repositories.getByAccNo
import ac.uk.ebi.biostd.persistence.doc.mapping.to.ToExtSubmissionMapper
import ac.uk.ebi.biostd.persistence.doc.model.DocSubmissionRequest
import ac.uk.ebi.biostd.persistence.doc.model.asBasicSubmission
import ac.uk.ebi.biostd.persistence.doc.model.asSubmittedRequest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.toList
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
import uk.ac.ebi.biostd.extended.model.ExtSubmission
import uk.ac.ebi.biostd.extended.model.ExtSubmissionInfo
import uk.ac.ebi.biostd.extended.model.StorageMode
import uk.ac.ebi.biostd.extended.serialization.service.ExtSerializationService
import uk.ac.ebi.biostd.integration.SerializationService
import uk.ac.ebi.biostd.integration.SubFormat.Companion.JSON
import uk.ac.ebi.biostd.model.RequestStatus
import uk.ac.ebi.biostd.model.RequestStatus.SUBMITTED
import uk.ac.ebi.biostd.model.constants.ProcessingStatus.INVALID
import uk.ac.ebi.biostd.model.constants.ProcessingStatus.PROCESSED
import uk.ac.ebi.biostd.model.constants.ProcessingStatus.PROCESSING
import uk.ac.ebi.biostd.persistence.common.model.BasicSubmission
import uk.ac.ebi.biostd.persistence.common.request.SubmissionFilter
import uk.ac.ebi.biostd.persistence.common.request.SubmissionListFilter
import uk.ac.ebi.biostd.persistence.common.service.SubmissionPersistenceQueryService
import java.time.ZoneOffset.UTC
import kotlin.math.max

@Suppress("TooManyFunctions")
internal class SubmissionMongoPersistenceQueryService(
    private val submissionRepo: SubmissionDocDataRepository,
    private val toExtSubmissionMapper: ToExtSubmissionMapper,
    private val extSerializationService: ExtSerializationService,
    private val serializationService: SerializationService,
    private val requestRepository: SubmissionRequestDocDataRepository,
) : SubmissionPersistenceQueryService {
    override suspend fun existByAccNo(accNo: String): Boolean = submissionRepo.existsByAccNo(accNo)

    override suspend fun existByAccNoAndVersion(
        accNo: String,
        version: Int,
    ): Boolean = submissionRepo.existsByAccNoAndVersion(accNo, version)

    override suspend fun existActiveByAccNo(accNo: String): Boolean = submissionRepo.existsByAccNoAndVersionGreaterThan(accNo, 0)

    override suspend fun findExtByAccNo(
        accNo: String,
        includeFileListFiles: Boolean,
        includeLinkListLinks: Boolean,
    ): ExtSubmission? {
        val findByAccNo = submissionRepo.findByAccNo(accNo)
        return findByAccNo?.let {
            toExtSubmissionMapper.toExtSubmission(
                it,
                includeFileListFiles,
                includeLinkListLinks,
            )
        }
    }

    override suspend fun findLatestInactiveByAccNo(
        accNo: String,
        includeFileListFiles: Boolean,
        includeLinkListLinks: Boolean,
    ): ExtSubmission? {
        val findByAccNo = submissionRepo.findFirstByAccNoAndVersionLessThanOrderByVersion(accNo)
        return findByAccNo?.let {
            toExtSubmissionMapper.toExtSubmission(
                it,
                includeFileListFiles,
                includeLinkListLinks,
            )
        }
    }

    override suspend fun getExtByAccNo(
        accNo: String,
        includeFileListFiles: Boolean,
        includeLinkListLinks: Boolean,
    ): ExtSubmission {
        val submission = submissionRepo.getByAccNo(accNo)
        return toExtSubmissionMapper.toExtSubmission(submission, includeFileListFiles, includeLinkListLinks)
    }

    override suspend fun findAllActive(
        includeFileListFiles: Boolean,
        includeLinkListLinks: Boolean,
    ): Flow<ExtSubmission> =
        submissionRepo
            .findAllByVersionGreaterThan(0)
            .map { toExtSubmissionMapper.toExtSubmission(it, includeFileListFiles, includeLinkListLinks) }

    override suspend fun getExtByAccNoAndVersion(
        accNo: String,
        version: Int,
        includeFileListFiles: Boolean,
        includeLinkListLinks: Boolean,
    ): ExtSubmission {
        val document = submissionRepo.getByAccNoAndVersion(accNo, version)
        return toExtSubmissionMapper.toExtSubmission(document, includeFileListFiles, includeLinkListLinks)
    }

    override suspend fun getExtendedSubmissions(filter: SubmissionFilter): Page<ExtSubmission> {
        val page = submissionRepo.getSubmissionsPage(filter)
        val items =
            page.content.map {
                toExtSubmissionMapper.toExtSubmission(it, includeFileListFiles = false, includeLinkListLinks = false)
            }
        return PageImpl(items.toList(), PageRequest.of(filter.pageNumber, filter.limit), page.totalElements)
    }

    override suspend fun findCoreInfo(accNo: String): ExtSubmissionInfo? {
        val sub = submissionRepo.findByAccNo(accNo)
        return sub?.let { Info(it.accNo, it.version, it.owner, it.released, it.secretKey, it.relPath, it.storageMode) }
    }

    override suspend fun getCoreInfoByAccNoAndVersion(
        accNo: String,
        version: Int,
    ): ExtSubmissionInfo {
        val sub = submissionRepo.getByAccNoAndVersion(accNo, version)
        return Info(sub.accNo, sub.version, sub.owner, sub.released, sub.secretKey, sub.relPath, sub.storageMode)
    }

    private data class Info(
        override val accNo: String,
        override val version: Int,
        override val owner: String,
        override val released: Boolean,
        override val secretKey: String,
        override val relPath: String,
        override val storageMode: StorageMode,
    ) : ExtSubmissionInfo

    override suspend fun getSubmissionsByUser(filter: SubmissionListFilter): List<BasicSubmission> {
        val (activeRequests, requests) = requestRepository.findActiveRequests(filter)
        val submissionFilter =
            filter.copy(
                limit = filter.limit - requests.size,
                offset = max(0, filter.offset - activeRequests),
                notIncludeAccNo = requestRepository.findActiveRequestsAccNo(filter),
            )

        return requests
            .map { asBasicSubmission(it) }
            .plus(findSubmissions(submissionFilter))
    }

    override suspend fun getSubmissionsByOwner(
        owner: String,
        accNoList: List<String>,
    ): Flow<BasicSubmission> =
        submissionRepo
            .getSubmissionsByOwner(owner, accNoList)
            .map { it.asBasicSubmission(PROCESSED) }

    private fun asBasicSubmission(rqt: DocSubmissionRequest): BasicSubmission {
        if (rqt.status == SUBMITTED) {
            val submission = serializationService.deserializeSubmission(rqt.draft.toString(), JSON)
            return submission.asSubmittedRequest(rqt.owner, rqt.creationTime.atOffset(UTC), rqt.newSubmission)
        }

        val submission = extSerializationService.deserialize(rqt.process?.submission.toString())
        return when (rqt.status) {
            RequestStatus.INVALID -> submission.asBasicSubmission(INVALID, rqt.newSubmission, rqt.errors)
            else -> submission.asBasicSubmission(PROCESSING, rqt.newSubmission)
        }
    }

    private suspend fun findSubmissions(filter: SubmissionListFilter): List<BasicSubmission> =
        when (filter.limit) {
            0 -> emptyList()
            else -> submissionRepo.getSubmissions(filter).map { it.asBasicSubmission(PROCESSED) }.toList()
        }
}
