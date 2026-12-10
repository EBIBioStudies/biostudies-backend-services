package ac.uk.ebi.biostd.persistence.doc.db.data

import ac.uk.ebi.biostd.persistence.doc.commons.collection
import ac.uk.ebi.biostd.persistence.doc.db.converters.shared.DocRequestFields.RQT_ACC_NO
import ac.uk.ebi.biostd.persistence.doc.db.converters.shared.DocRequestFields.RQT_DRAFT
import ac.uk.ebi.biostd.persistence.doc.db.converters.shared.DocRequestFields.RQT_ERRORS
import ac.uk.ebi.biostd.persistence.doc.db.converters.shared.DocRequestFields.RQT_FILE_CHANGES
import ac.uk.ebi.biostd.persistence.doc.db.converters.shared.DocRequestFields.RQT_IDX
import ac.uk.ebi.biostd.persistence.doc.db.converters.shared.DocRequestFields.RQT_MODIFICATION_TIME
import ac.uk.ebi.biostd.persistence.doc.db.converters.shared.DocRequestFields.RQT_OWNER
import ac.uk.ebi.biostd.persistence.doc.db.converters.shared.DocRequestFields.RQT_PREV_SUB_VERSION
import ac.uk.ebi.biostd.persistence.doc.db.converters.shared.DocRequestFields.RQT_PROCESS
import ac.uk.ebi.biostd.persistence.doc.db.converters.shared.DocRequestFields.RQT_STATUS
import ac.uk.ebi.biostd.persistence.doc.db.converters.shared.DocRequestFields.RQT_STATUS_CHANGES
import ac.uk.ebi.biostd.persistence.doc.db.converters.shared.DocRequestFields.RQT_STATUS_CHANGE_END_TIME
import ac.uk.ebi.biostd.persistence.doc.db.converters.shared.DocRequestFields.RQT_STATUS_CHANGE_RESULT
import ac.uk.ebi.biostd.persistence.doc.db.converters.shared.DocRequestFields.RQT_STATUS_CHANGE_STATUS_ID
import ac.uk.ebi.biostd.persistence.doc.db.converters.shared.DocRequestFields.RQT_TOTAL_FILES
import ac.uk.ebi.biostd.persistence.doc.db.converters.shared.DocRequestFields.RQT_VERSION
import ac.uk.ebi.biostd.persistence.doc.db.converters.shared.DocSubmissionFields.SUB
import ac.uk.ebi.biostd.persistence.doc.db.converters.shared.DocSubmissionFields.SUB_ACC_NO
import ac.uk.ebi.biostd.persistence.doc.db.converters.shared.DocSubmissionFields.SUB_VERSION
import ac.uk.ebi.biostd.persistence.doc.db.converters.shared.DocSubmissionRequestFileFields.RQT_CLEAN_UP_RECORD
import ac.uk.ebi.biostd.persistence.doc.db.converters.shared.DocSubmissionRequestFileFields.RQT_FILE_FILE
import ac.uk.ebi.biostd.persistence.doc.db.converters.shared.DocSubmissionRequestFileFields.RQT_FILE_PATH
import ac.uk.ebi.biostd.persistence.doc.db.converters.shared.DocSubmissionRequestFileFields.RQT_FILE_SOURCE_FILE
import ac.uk.ebi.biostd.persistence.doc.db.converters.shared.DocSubmissionRequestFileFields.RQT_FILE_SOURCE_TYPE
import ac.uk.ebi.biostd.persistence.doc.db.converters.shared.DocSubmissionRequestFileFields.RQT_FILE_STATUS
import ac.uk.ebi.biostd.persistence.doc.db.converters.shared.DocSubmissionRequestFileFields.RQT_FILE_SUB_ACC_NO
import ac.uk.ebi.biostd.persistence.doc.db.converters.shared.DocSubmissionRequestFileFields.RQT_FILE_SUB_VERSION
import ac.uk.ebi.biostd.persistence.doc.db.reactive.repositories.SubmissionRequestRepository
import ac.uk.ebi.biostd.persistence.doc.model.CollectionNames.SUB_RQT
import ac.uk.ebi.biostd.persistence.doc.model.CollectionNames.SUB_RQT_ARCHIVE
import ac.uk.ebi.biostd.persistence.doc.model.CollectionNames.SUB_RQT_FILES
import ac.uk.ebi.biostd.persistence.doc.model.CollectionNames.SUB_RQT_FILES_ARCHIVE
import ac.uk.ebi.biostd.persistence.doc.model.DocRequestStatusChanges
import ac.uk.ebi.biostd.persistence.doc.model.DocSubmissionRequest
import ac.uk.ebi.biostd.persistence.doc.model.DocSubmissionRequestFile
import com.mongodb.BasicDBObject.parse
import com.mongodb.client.model.Filters
import com.mongodb.client.model.UpdateOneModel
import com.mongodb.client.model.UpdateOptions
import com.mongodb.client.model.Updates
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.reactive.asFlow
import kotlinx.coroutines.reactive.awaitFirstOrNull
import kotlinx.coroutines.reactive.awaitSingle
import kotlinx.coroutines.reactor.awaitSingle
import kotlinx.coroutines.reactor.awaitSingleOrNull
import org.bson.Document
import org.bson.types.ObjectId
import org.springframework.data.mongodb.core.FindAndModifyOptions
import org.springframework.data.mongodb.core.ReactiveMongoTemplate
import org.springframework.data.mongodb.core.aggregate
import org.springframework.data.mongodb.core.aggregation.Aggregation
import org.springframework.data.mongodb.core.aggregation.Aggregation.match
import org.springframework.data.mongodb.core.aggregation.AggregationOptions
import org.springframework.data.mongodb.core.aggregation.Fields
import org.springframework.data.mongodb.core.aggregation.MergeOperation.WhenDocumentsDontMatch
import org.springframework.data.mongodb.core.aggregation.MergeOperation.WhenDocumentsMatch
import org.springframework.data.mongodb.core.count
import org.springframework.data.mongodb.core.find
import org.springframework.data.mongodb.core.findAndModify
import org.springframework.data.mongodb.core.query.Criteria
import org.springframework.data.mongodb.core.query.Criteria.where
import org.springframework.data.mongodb.core.query.Query
import org.springframework.data.mongodb.core.query.Update
import org.springframework.data.mongodb.core.query.Update.update
import org.springframework.data.mongodb.core.updateFirst
import org.springframework.data.mongodb.core.updateMulti
import org.springframework.data.mongodb.core.upsert
import uk.ac.ebi.biostd.extended.serialization.service.ExtSerializationService
import uk.ac.ebi.biostd.model.RequestStatus
import uk.ac.ebi.biostd.model.RequestStatus.Companion.ACTIVE_STATUS
import uk.ac.ebi.biostd.model.RequestStatus.Companion.PROCESSED_STATUS
import uk.ac.ebi.biostd.model.RequestStatus.DRAFT
import uk.ac.ebi.biostd.persistence.common.exception.SubmissionRequestNotFoundException
import uk.ac.ebi.biostd.persistence.common.model.SubmissionRequestFile
import uk.ac.ebi.biostd.persistence.common.model.action
import uk.ac.ebi.biostd.persistence.common.request.SubmissionListFilter
import java.time.Instant

@Suppress("TooManyFunctions")
class SubmissionRequestDocDataRepository(
    private val mongoTemplate: ReactiveMongoTemplate,
    private val extSerializationService: ExtSerializationService,
    private val submissionRequestRepository: SubmissionRequestRepository,
) : SubmissionRequestRepository by submissionRequestRepository {
    suspend fun transferDrafts(
        owner: String,
        newOwner: String,
    ) {
        val query = Query(where(RQT_OWNER).`is`(owner).and(RQT_STATUS).`is`(DRAFT))
        mongoTemplate.updateMulti<DocSubmissionRequest>(query, update(RQT_OWNER, newOwner)).awaitSingleOrNull()
    }

    suspend fun saveRequest(request: DocSubmissionRequest): DocSubmissionRequest {
        val query =
            Query(
                where(RQT_ACC_NO)
                    .`is`(request.accNo)
                    .andOperator(where(RQT_VERSION).`is`(request.version), where(RQT_STATUS).nin(PROCESSED_STATUS)),
            )
        mongoTemplate
            .upsert<DocSubmissionRequest>(
                query,
                request.asUpsert(),
            ).awaitSingle()

        return submissionRequestRepository.getByAccNoAndVersion(request.accNo, request.version)
    }

    /**
     * Archive the given request. Note that {@see Document} is used rathet than specific entity type to avoid schema
     * changes to affect operation.
     */
    suspend fun archiveRequest(
        accNo: String,
        version: Int,
    ): Long {
        var criteria =
            where(RQT_FILE_SUB_ACC_NO)
                .`is`(accNo)
                .andOperator(where(RQT_FILE_SUB_VERSION).`is`(version))

        suspend fun archiveRequestFiles(): Long {
            var mergeOperation =
                Aggregation
                    .merge()
                    .intoCollection(SUB_RQT_FILES_ARCHIVE)
                    .on(Fields.UNDERSCORE_ID)
                    .whenMatched(WhenDocumentsMatch.replaceDocument())
                    .whenNotMatched(WhenDocumentsDontMatch.insertNewDocument())
                    .build()
            val aggregation =
                Aggregation
                    .newAggregation(
                        Document::class.java,
                        match(criteria),
                        mergeOperation,
                    ).withOptions(
                        AggregationOptions
                            .builder()
                            .allowDiskUse(true)
                            .skipOutput()
                            .build(),
                    )
            mongoTemplate
                .aggregate<Document>(aggregation, SUB_RQT_FILES)
                .awaitFirstOrNull()
            return mongoTemplate.count(Query().addCriteria(criteria), SUB_RQT_FILES_ARCHIVE).awaitSingle()
        }

        suspend fun archiveRequest() {
            var mergeOperation =
                Aggregation
                    .merge()
                    .intoCollection(SUB_RQT_ARCHIVE)
                    .on(Fields.UNDERSCORE_ID)
                    .whenMatched(WhenDocumentsMatch.replaceDocument())
                    .whenNotMatched(WhenDocumentsDontMatch.insertNewDocument())
                    .build()
            val aggregation =
                Aggregation
                    .newAggregation(
                        Document::class.java,
                        match(criteria),
                        mergeOperation,
                    ).withOptions(
                        AggregationOptions
                            .builder()
                            .allowDiskUse(true)
                            .skipOutput()
                            .build(),
                    )
            mongoTemplate
                .aggregate<Document>(aggregation, SUB_RQT)
                .awaitFirstOrNull()
        }

        val archivedFiles = archiveRequestFiles()
        archiveRequest()
        return archivedFiles
    }

    suspend fun findActiveRequests(filter: SubmissionListFilter): Pair<Int, List<DocSubmissionRequest>> {
        val query = Query().addCriteria(createQuery(filter))
        val requestCount = mongoTemplate.count<DocSubmissionRequest>(query).awaitSingle()
        return when {
            requestCount <= filter.offset -> requestCount.toInt() to emptyList()
            else -> requestCount.toInt() to findActiveRequests(query, filter.offset, filter.limit)
        }
    }

    suspend fun findActiveRequestsAccNo(filter: SubmissionListFilter): Set<String> =
        mongoTemplate
            .findDistinct(
                Query().addCriteria(createQuery(filter)),
                RQT_ACC_NO,
                DocSubmissionRequest::class.java,
                String::class.java,
            ).asFlow()
            .toList()
            .toSet()

    suspend fun getRequest(
        accNo: String,
        version: Int,
    ): DocSubmissionRequest =
        submissionRequestRepository
            .findByAccNoAndVersion(accNo, version)
            ?: throw SubmissionRequestNotFoundException(accNo, version)

    suspend fun getRequest(
        accNo: String,
        version: Int,
        status: RequestStatus,
        processId: String,
    ): Pair<String, DocSubmissionRequest> {
        val statusId = ObjectId()
        val statusChange =
            DocRequestStatusChanges(
                status = status.action,
                statusId = statusId,
                processId = processId,
                startTime = Instant.now(),
                endTime = null,
                result = null,
            )
        val update = Update().addToSet("$RQT_PROCESS.$RQT_STATUS_CHANGES", statusChange)
        val query =
            Query(
                where(RQT_ACC_NO)
                    .`is`(accNo)
                    .and(RQT_VERSION)
                    .`is`(version)
                    .and(RQT_STATUS)
                    .`is`(status),
            )
        val result =
            mongoTemplate
                .findAndModify<DocSubmissionRequest>(
                    query,
                    update,
                    FindAndModifyOptions.options().returnNew(true),
                ).awaitSingle()
        return statusId.toString() to result
    }

    private suspend fun findActiveRequests(
        query: Query,
        skip: Long,
        limit: Int,
    ): List<DocSubmissionRequest> =
        mongoTemplate
            .find<DocSubmissionRequest>(query.skip(skip).limit(limit))
            .asFlow()
            .toList()

    @Suppress("SpreadOperator")
    private fun createQuery(filter: SubmissionListFilter): Criteria {
        val criteria =
            buildList<Criteria> {
                add(where(RQT_OWNER).`is`(filter.filterUser))
                add(where(RQT_STATUS).`in`(ACTIVE_STATUS))
                if (filter.accNo != null) {
                    add(where(RQT_ACC_NO).`is`(filter.accNo))
                }
            }
        return Criteria().andOperator(criteria)
    }

    suspend fun increaseIndex(
        accNo: String,
        version: Int,
        increase: Int,
    ) {
        val update = Update().inc("$RQT_PROCESS.$RQT_IDX", increase).currentDate(RQT_MODIFICATION_TIME)
        val query = Query(where(SUB_ACC_NO).`is`(accNo).andOperator(where(SUB_VERSION).`is`(version)))
        mongoTemplate.updateFirst<DocSubmissionRequest>(query, update).awaitSingleOrNull()
    }

    suspend fun upsertSubRqtFile(file: SubmissionRequestFile) {
        val serializedFile = parse(extSerializationService.serialize(file.file))
        val serializedSourceFile = parse(extSerializationService.serialize(file.sourceFile))
        val update =
            update(RQT_FILE_FILE, serializedFile)
                .set(RQT_FILE_SOURCE_FILE, serializedSourceFile)
                .set(RQT_FILE_STATUS, file.status)
                .set(RQT_FILE_SOURCE_TYPE, file.sourceType)
        val where =
            where(RQT_FILE_SUB_ACC_NO)
                .`is`(file.accNo)
                .andOperator(
                    where(RQT_FILE_SUB_VERSION).`is`(file.version),
                    where(RQT_FILE_PATH).`is`(file.path),
                    where(RQT_CLEAN_UP_RECORD).`is`(file.cleanUpRecord),
                )

        mongoTemplate.upsert<DocSubmissionRequestFile>(Query(where), update).awaitSingleOrNull()
    }

    suspend fun updateSubRqtFiles(files: List<SubmissionRequestFile>) {
        fun asUpdateModel(file: SubmissionRequestFile) =
            UpdateOneModel<Document>(
                Filters.and(
                    Filters.eq(RQT_FILE_SUB_ACC_NO, file.accNo),
                    Filters.eq(RQT_FILE_SUB_VERSION, file.version),
                    Filters.eq(RQT_FILE_PATH, file.path),
                    Filters.eq(RQT_CLEAN_UP_RECORD, file.cleanUpRecord),
                ),
                listOf(
                    Updates.set(RQT_FILE_STATUS, file.status),
                    Updates.set(RQT_FILE_SOURCE_TYPE, file.sourceType),
                    Updates.set(RQT_FILE_FILE, parse(extSerializationService.serialize(file.file))),
                    Updates.set(RQT_FILE_SOURCE_FILE, parse(extSerializationService.serialize(file.sourceFile))),
                ),
                UpdateOptions().upsert(true),
            )

        val bulkOperations = files.map { file -> asUpdateModel(file) }
        mongoTemplate.collection<DocSubmissionRequestFile>().bulkWrite(bulkOperations).awaitSingle()
    }

    suspend fun updateRqtDraft(
        accNo: String,
        owner: String,
        draft: String,
        modificationTime: Instant,
    ) {
        val update = update(RQT_DRAFT, draft).set(RQT_MODIFICATION_TIME, modificationTime)
        val where =
            where(RQT_ACC_NO)
                .`is`(accNo)
                .andOperator(
                    where(RQT_OWNER).`is`(owner),
                    where(RQT_STATUS).nin(PROCESSED_STATUS),
                )

        mongoTemplate.updateFirst<DocSubmissionRequest>(Query(where), update).awaitSingleOrNull()
    }

    suspend fun setSubRequestErrors(
        accNo: String,
        owner: String,
        errors: List<String>,
        modificationTime: Instant,
    ) {
        val update = update(RQT_ERRORS, errors).set(RQT_MODIFICATION_TIME, modificationTime)
        val where =
            where(RQT_ACC_NO)
                .`is`(accNo)
                .andOperator(where(RQT_OWNER).`is`(owner), where(RQT_STATUS).nin(PROCESSED_STATUS))

        mongoTemplate.updateFirst<DocSubmissionRequest>(Query(where), update).awaitSingleOrNull()
    }

    suspend fun setRequestDraftStatus(
        accNo: String,
        owner: String,
        status: RequestStatus,
        modificationTime: Instant,
    ) {
        val update = update(RQT_STATUS, status).set(RQT_MODIFICATION_TIME, modificationTime)
        val where =
            where(RQT_ACC_NO)
                .`is`(accNo)
                .andOperator(
                    where(RQT_OWNER).`is`(owner),
                    where(RQT_STATUS).nin(PROCESSED_STATUS),
                )
        mongoTemplate.updateFirst<DocSubmissionRequest>(Query(where), update).awaitSingleOrNull()
    }

    suspend fun updateSubmissionRequest(
        rqt: DocSubmissionRequest,
        processId: String,
        processEndTime: Instant,
        processResult: ProcessResult,
    ) {
        val query =
            Query(
                where(SUB_ACC_NO)
                    .`is`(rqt.accNo)
                    .and(SUB_VERSION)
                    .`is`(rqt.version)
                    .and("$RQT_PROCESS.$RQT_STATUS_CHANGES.$RQT_STATUS_CHANGE_STATUS_ID")
                    .`is`(ObjectId(processId)),
            )
        val update =
            Update()
                .set(RQT_STATUS, rqt.status)
                .set(RQT_MODIFICATION_TIME, rqt.modificationTime)
                .set(RQT_ERRORS, rqt.errors)
                .set("$RQT_PROCESS.$SUB", rqt.process?.submission)
                .set("$RQT_PROCESS.$RQT_TOTAL_FILES", rqt.process?.totalFiles)
                .set("$RQT_PROCESS.$RQT_IDX", rqt.process?.currentIndex)
                .set("$RQT_PROCESS.$RQT_TOTAL_FILES", rqt.process?.totalFiles)
                .set("$RQT_PROCESS.$RQT_FILE_CHANGES", rqt.process?.fileChanges)
                .set("$RQT_PROCESS.$RQT_PREV_SUB_VERSION", rqt.process?.previousVersion)
                .set("$RQT_PROCESS.$RQT_STATUS_CHANGES.$.$RQT_STATUS_CHANGE_END_TIME", processEndTime)
                .set("$RQT_PROCESS.$RQT_STATUS_CHANGES.$.$RQT_STATUS_CHANGE_RESULT", processResult.toString())
        mongoTemplate.updateFirst<DocSubmissionRequest>(query, update).awaitSingleOrNull()
    }
}

enum class ProcessResult {
    SUCCESS,
    ERROR,
}
