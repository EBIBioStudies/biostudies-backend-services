package uk.ac.ebi.biostd.submission.domain.submitter

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.joinAll
import mu.KotlinLogging
import uk.ac.ebi.biostd.common.properties.ApplicationProperties
import uk.ac.ebi.biostd.coroutines.waitUntil
import uk.ac.ebi.biostd.events.service.EventsPublisherService
import uk.ac.ebi.biostd.extended.model.ExtSubmission
import uk.ac.ebi.biostd.model.RequestStatus
import uk.ac.ebi.biostd.model.RequestStatus.CHECK_RELEASED
import uk.ac.ebi.biostd.model.RequestStatus.CLEANED
import uk.ac.ebi.biostd.model.RequestStatus.DRAFT
import uk.ac.ebi.biostd.model.RequestStatus.FILES_COPIED
import uk.ac.ebi.biostd.model.RequestStatus.FILES_VALIDATED
import uk.ac.ebi.biostd.model.RequestStatus.INDEXED
import uk.ac.ebi.biostd.model.RequestStatus.INDEXED_CLEANED
import uk.ac.ebi.biostd.model.RequestStatus.INVALID
import uk.ac.ebi.biostd.model.RequestStatus.LOADED
import uk.ac.ebi.biostd.model.RequestStatus.PERSISTED
import uk.ac.ebi.biostd.model.RequestStatus.POST_PROCESSED
import uk.ac.ebi.biostd.model.RequestStatus.PROCESSED
import uk.ac.ebi.biostd.model.RequestStatus.REQUESTED
import uk.ac.ebi.biostd.model.RequestStatus.SUBMITTED
import uk.ac.ebi.biostd.model.RequestStatus.VALIDATED
import uk.ac.ebi.biostd.model.SubmissionId
import uk.ac.ebi.biostd.persistence.common.model.SubmissionRequest
import uk.ac.ebi.biostd.persistence.common.request.ExtSubmitRequest
import uk.ac.ebi.biostd.persistence.common.service.SubmissionRequestPersistenceService
import uk.ac.ebi.biostd.submission.domain.extended.ExtSubmissionQueryService
import uk.ac.ebi.biostd.submission.domain.request.SubmissionRequestCleanIndexer
import uk.ac.ebi.biostd.submission.domain.request.SubmissionRequestCleaner
import uk.ac.ebi.biostd.submission.domain.request.SubmissionRequestFilesValidator
import uk.ac.ebi.biostd.submission.domain.request.SubmissionRequestIndexer
import uk.ac.ebi.biostd.submission.domain.request.SubmissionRequestLoader
import uk.ac.ebi.biostd.submission.domain.request.SubmissionRequestPostProcessor
import uk.ac.ebi.biostd.submission.domain.request.SubmissionRequestProcessor
import uk.ac.ebi.biostd.submission.domain.request.SubmissionRequestReleaser
import uk.ac.ebi.biostd.submission.domain.request.SubmissionRequestSaver
import uk.ac.ebi.biostd.submission.domain.request.SubmissionRequestValidator
import kotlin.time.Duration

private val logger = KotlinLogging.logger {}

@Suppress("CyclomaticComplexMethod", "LongParameterList", "TooManyFunctions")
class LocalExtSubmissionSubmitter(
    private val properties: ApplicationProperties,
    private val requestService: SubmissionRequestPersistenceService,
    private val requestFilesValidator: SubmissionRequestFilesValidator,
    private val requestIndexer: SubmissionRequestIndexer,
    private val requestLoader: SubmissionRequestLoader,
    private val requestToCleanIndexer: SubmissionRequestCleanIndexer,
    private val requestValidator: SubmissionRequestValidator,
    private val requestProcessor: SubmissionRequestProcessor,
    private val requestReleaser: SubmissionRequestReleaser,
    private val requestCleaner: SubmissionRequestCleaner,
    private val requestSaver: SubmissionRequestSaver,
    private val requestPostProcessor: SubmissionRequestPostProcessor,
    private val submissionQueryService: ExtSubmissionQueryService,
    private val eventsPublisherService: EventsPublisherService,
) : ExtSubmissionSubmitter {
    override suspend fun createRqt(rqt: ExtSubmitRequest): SubmissionId {
        val sub = rqt.submission
        val request =
            SubmissionRequest(
                accNo = sub.accNo,
                version = sub.version,
                owner = rqt.owner,
                submission = sub,
                notifyTo = rqt.onBehalfUser ?: rqt.owner,
                silentMode = rqt.silentMode,
                files = rqt.requestFiles,
                previousVersion = rqt.previousVersion,
                newSubmission = rqt.newSubmission,
                onBehalfUser = rqt.onBehalfUser,
                preferredSources = rqt.preferredSources,
                singleJobMode = rqt.singleJobMode,
            )
        return requestService.saveRequest(request)
    }

    override suspend fun handleRequest(
        accNo: String,
        version: Int,
        waitTime: Duration,
    ): ExtSubmission {
        handleRequestAsync(accNo, version)
        waitUntil(timeout = waitTime) { requestService.isRequestCompleted(accNo, version) }
        return submissionQueryService.getExtendedSubmission(accNo)
    }

    override suspend fun handleMany(
        submissions: List<SubmissionId>,
        waitTime: Duration,
    ): List<ExtSubmission> =
        coroutineScope {
            submissions
                .map { async { handleRequestSafely(waitTime, it) } }
                .awaitAll()
                .filterNotNull()
        }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun handleRequestSafely(
        waitTime: Duration,
        sub: SubmissionId,
    ): ExtSubmission? {
        try {
            return handleRequest(sub.accNo, sub.version, waitTime)
        } catch (e: Exception) {
            logger.error(e) { "Error processing submission ${sub.accNo}, ${sub.version}" }
            return null
        }
    }

    override suspend fun handleRequestAsync(
        accNo: String,
        version: Int,
    ) {
        val rqt = requestService.getRequest(accNo, version)
        when {
            rqt.process!!.singleJobMode -> completeRqt(accNo, version, rqt.status)
            else -> completeStage(accNo, version, rqt.status)
        }
    }

    override suspend fun handleManyAsync(submissions: List<SubmissionId>): Unit =
        coroutineScope {
            submissions
                .map { async { handleRequestAsync(it.accNo, it.version) } }
                .joinAll()
        }

    @Suppress("CyclomaticComplexMethod")
    private suspend fun completeRqt(
        accNo: String,
        version: Int,
        status: RequestStatus,
    ) {
        suspend fun fromProcessed() {
            requestPostProcessor.postProcess(accNo, version, properties.processId)
        }

        suspend fun fromSavedSubmission() {
            requestCleaner.cleanPreviousVersion(accNo, version, properties.processId)
            fromProcessed()
        }

        suspend fun fromCheckReleased() {
            val rqt = requestSaver.saveRequest(accNo, version, properties.processId)
            val process = rqt.process!!
            if (process.silentMode.not()) eventsPublisherService.submissionSubmitted(accNo, process.notifyTo)
            fromSavedSubmission()
        }

        suspend fun fromFilesCopied() {
            requestReleaser.checkReleased(accNo, version, properties.processId)
            fromCheckReleased()
        }

        suspend fun fromCleaned() {
            requestProcessor.processRequest(accNo, version, properties.processId)
            fromFilesCopied()
        }

        suspend fun fromValidated() {
            requestCleaner.cleanCurrentVersion(accNo, version, properties.processId)
            fromCleaned()
        }

        suspend fun fromIndexedToClean() {
            val request = requestValidator.validateRequest(accNo, version, properties.processId)
            if (request.status == VALIDATED) fromValidated()
        }

        suspend fun fromLoaded() {
            requestToCleanIndexer.indexToCleanRequest(accNo, version, properties.processId)
            fromIndexedToClean()
        }

        suspend fun fromIndexed() {
            requestLoader.loadRequest(accNo, version, properties.processId)
            fromLoaded()
        }

        suspend fun fromFilesValidated() {
            requestIndexer.indexRequest(accNo, version, properties.processId)
            fromIndexed()
        }

        suspend fun fromRequested() {
            val request = requestFilesValidator.checkFiles(accNo, version, properties.processId)
            if (request.status == FILES_VALIDATED) fromFilesValidated()
        }

        when (status) {
            DRAFT -> TODO()
            SUBMITTED -> TODO()
            REQUESTED -> fromRequested()
            FILES_VALIDATED -> fromFilesValidated()
            INDEXED -> fromIndexed()
            LOADED -> fromLoaded()
            INDEXED_CLEANED -> fromIndexedToClean()
            VALIDATED -> fromValidated()
            CLEANED -> fromCleaned()
            FILES_COPIED -> fromFilesCopied()
            CHECK_RELEASED -> fromCheckReleased()
            PERSISTED -> fromSavedSubmission()
            PROCESSED -> fromProcessed()
            INVALID -> logger.info { "Submission, $accNo, $version is in INVALID. Errors need to be fixed." }
            POST_PROCESSED -> logger.info { "Submission, $accNo, $version has been already processed." }
        }
    }

    private suspend fun completeStage(
        accNo: String,
        version: Int,
        status: RequestStatus,
    ) {
        when (status) {
            DRAFT -> TODO()
            SUBMITTED -> TODO()
            REQUESTED -> validateFiles(accNo, version)
            FILES_VALIDATED -> indexRequest(accNo, version)
            INDEXED -> loadRequest(accNo, version)
            LOADED -> indexToCleanRequest(accNo, version)
            INDEXED_CLEANED -> validateRequest(accNo, version)
            VALIDATED -> cleanRequest(accNo, version)
            CLEANED -> processRequest(accNo, version)
            FILES_COPIED -> checkReleased(accNo, version)
            CHECK_RELEASED -> saveRequest(accNo, version)
            PERSISTED -> finalizeRequest(accNo, version)
            PROCESSED -> postProcessing(accNo, version)
            INVALID -> logger.info { "Submission $accNo, $version is in an invalid state" }
            POST_PROCESSED -> logger.info { "Submission $accNo, $version has been already processed." }
        }
    }

    private suspend fun validateFiles(
        accNo: String,
        version: Int,
    ) {
        val request = requestFilesValidator.checkFiles(accNo, version, properties.processId)
        if (request.status == FILES_VALIDATED) eventsPublisherService.filesValidated(accNo, version)
    }

    private suspend fun indexRequest(
        accNo: String,
        version: Int,
    ) {
        requestIndexer.indexRequest(accNo, version, properties.processId)
        eventsPublisherService.requestIndexed(accNo, version)
    }

    private suspend fun loadRequest(
        accNo: String,
        version: Int,
    ) {
        requestLoader.loadRequest(accNo, version, properties.processId)
        eventsPublisherService.requestLoaded(accNo, version)
    }

    private suspend fun indexToCleanRequest(
        accNo: String,
        version: Int,
    ) {
        requestToCleanIndexer.indexToCleanRequest(accNo, version, properties.processId)
        eventsPublisherService.requestIndexedToClean(accNo, version)
    }

    private suspend fun validateRequest(
        accNo: String,
        version: Int,
    ) {
        val request = requestValidator.validateRequest(accNo, version, properties.processId)
        if (request.status == VALIDATED) eventsPublisherService.requestValidated(accNo, version)
    }

    private suspend fun cleanRequest(
        accNo: String,
        version: Int,
    ) {
        requestCleaner.cleanCurrentVersion(accNo, version, properties.processId)
        eventsPublisherService.requestCleaned(accNo, version)
    }

    private suspend fun processRequest(
        accNo: String,
        version: Int,
    ) {
        requestProcessor.processRequest(accNo, version, properties.processId)
        eventsPublisherService.requestFilesCopied(accNo, version)
    }

    private suspend fun checkReleased(
        accNo: String,
        version: Int,
    ) {
        requestReleaser.checkReleased(accNo, version, properties.processId)
        eventsPublisherService.requestCheckedRelease(accNo, version)
    }

    private suspend fun saveRequest(
        accNo: String,
        version: Int,
    ) {
        val rqt = requestSaver.saveRequest(accNo, version, properties.processId)
        val process = rqt.process!!
        if (process.silentMode.not()) eventsPublisherService.submissionSubmitted(accNo, process.notifyTo)
        eventsPublisherService.submissionPersisted(accNo, version)
    }

    private suspend fun finalizeRequest(
        accNo: String,
        version: Int,
    ) {
        requestCleaner.cleanPreviousVersion(accNo, version, properties.processId)
        eventsPublisherService.submissionFinalized(accNo, version)
    }

    private suspend fun postProcessing(
        accNo: String,
        version: Int,
    ) {
        requestPostProcessor.postProcess(accNo, version, properties.processId)
        eventsPublisherService.submissionPostProcessed(accNo, version)
    }
}
