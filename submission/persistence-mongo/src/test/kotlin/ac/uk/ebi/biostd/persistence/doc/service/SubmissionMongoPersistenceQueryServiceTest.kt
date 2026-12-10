package ac.uk.ebi.biostd.persistence.doc.service

import ac.uk.ebi.biostd.persistence.doc.db.data.SubmissionDocDataRepository
import ac.uk.ebi.biostd.persistence.doc.db.data.SubmissionRequestDocDataRepository
import ac.uk.ebi.biostd.persistence.doc.integration.MongoDbReposConfig
import ac.uk.ebi.biostd.persistence.doc.model.DocSubmissionRequest
import ac.uk.ebi.biostd.persistence.doc.test.doc.testDocSubmission
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.assertj.core.api.Assertions.assertThat
import org.bson.types.ObjectId
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.context.junit.jupiter.SpringExtension
import org.testcontainers.containers.MongoDBContainer
import org.testcontainers.containers.startupcheck.MinimumDurationRunningStartupCheckStrategy
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.utility.DockerImageName
import uk.ac.ebi.biostd.common.SerializationConfig
import uk.ac.ebi.biostd.db.MINIMUM_RUNNING_TIME
import uk.ac.ebi.biostd.db.MONGO_VERSION
import uk.ac.ebi.biostd.extended.serialization.integration.ExtSerializationConfig
import uk.ac.ebi.biostd.model.RequestStatus.SUBMITTED
import uk.ac.ebi.biostd.persistence.common.request.SubmissionListFilter
import java.time.Duration.ofSeconds
import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * The submissions list of a user is the user's active requests followed by the persisted submissions that have no
 * active request. Whatever the offset and limit, a page must be exactly that window of the one complete list: no
 * submission skipped, none repeated, none listed both as processing and as processed.
 */
@ExtendWith(SpringExtension::class)
@Testcontainers
@SpringBootTest(classes = [MongoDbReposConfig::class])
internal class SubmissionMongoPersistenceQueryServiceTest(
    @param:Autowired private val submissionRepo: SubmissionDocDataRepository,
    @param:Autowired private val requestRepo: SubmissionRequestDocDataRepository,
) {
    private val testInstance =
        SubmissionMongoPersistenceQueryService(
            submissionRepo,
            mockk(),
            ExtSerializationConfig.extSerializationService(),
            SerializationConfig.serializationService(),
            requestRepo,
        )

    @AfterEach
    fun afterEach() =
        runBlocking {
            submissionRepo.deleteAll()
            requestRepo.deleteAll()
        }

    @Test
    fun `pages in steps of the limit list every submission once`() =
        runTest {
            givenUserWithRequestsAndSubmissions()

            val pages = listOf(0L, 7L, 14L, 21L, 28L).map { accNos(offset = it, limit = 7) }

            assertThat(pages.map { it.size }).containsExactly(7, 7, 7, 7, 2)
            assertThat(pages.flatten())
                .doesNotHaveDuplicates()
                .containsExactlyInAnyOrderElementsOf(REQUESTS + SUBMISSIONS_WITHOUT_REQUEST)
        }

    @Test
    fun `any window is the same slice of the complete list`() =
        runTest {
            givenUserWithRequestsAndSubmissions()
            val complete = accNos(offset = 0, limit = 100)
            assertThat(complete).hasSize(TOTAL)

            // aligned and unaligned offsets, windows crossing the requests/submissions boundary, and past the end
            listOf(0L to 7, 3L to 7, 14L to 7, 15L to 10, 19L to 5, 20L to 5, 25L to 10, 28L to 7, 40L to 5)
                .forEach { (offset, limit) ->
                    assertThat(accNos(offset, limit))
                        .describedAs("offset=$offset limit=$limit")
                        .containsExactlyElementsOf(complete.drop(offset.toInt()).take(limit))
                }
        }

    private suspend fun accNos(
        offset: Long,
        limit: Int,
    ): List<String> =
        testInstance
            .getSubmissionsByUser(SubmissionListFilter(OWNER, offset = offset, limit = limit))
            .map { it.accNo }

    /**
     * 20 active requests R-01..R-20 and 10 persisted submissions S-01..S-10, plus a persisted submission that has an
     * active request (R-05), which must only be listed as the request.
     */
    private suspend fun givenUserWithRequestsAndSubmissions() {
        REQUESTS.forEachIndexed { index, accNo -> requestRepo.save(request(accNo, time(index))) }
        SUBMISSIONS_WITHOUT_REQUEST.forEachIndexed { index, accNo ->
            submissionRepo.save(submission(accNo, time(index)))
        }
        submissionRepo.save(submission("R-05", time(SUBMISSIONS_WITHOUT_REQUEST.size)))
    }

    private fun submission(
        accNo: String,
        modification: Instant,
    ) = testDocSubmission.copy(
        id = ObjectId(),
        accNo = accNo,
        version = 1,
        owner = OWNER,
        modificationTime = modification,
    )

    private fun request(
        accNo: String,
        modification: Instant,
    ) = DocSubmissionRequest(
        id = ObjectId(),
        accNo = accNo,
        version = 1,
        owner = OWNER,
        draft =
            """
            {
                "accno": "$accNo",
                "attributes": [{"name": "ReleaseDate", "value": "2026-01-01"}],
                "section": {"type": "Study"}
            }
            """.trimIndent(),
        status = SUBMITTED,
        creationTime = modification,
        modificationTime = modification,
        newSubmission = false,
        onBehalfUser = null,
        files = emptyList(),
        preferredSources = emptyList(),
        errors = emptyList(),
        process = null,
    )

    private fun time(index: Int): Instant = BASE_TIME.plusSeconds(index.toLong())

    companion object {
        private const val OWNER = "owner@mail.org"
        private val BASE_TIME: Instant = Instant.parse("2026-01-01T00:00:00Z").truncatedTo(ChronoUnit.MILLIS)
        private val REQUESTS = (1..20).map { "R-%02d".format(it) }
        private val SUBMISSIONS_WITHOUT_REQUEST = (1..10).map { "S-%02d".format(it) }
        private val TOTAL = REQUESTS.size + SUBMISSIONS_WITHOUT_REQUEST.size

        @Container
        val mongoContainer: MongoDBContainer =
            MongoDBContainer(DockerImageName.parse(MONGO_VERSION))
                .withStartupCheckStrategy(MinimumDurationRunningStartupCheckStrategy(ofSeconds(MINIMUM_RUNNING_TIME)))

        @JvmStatic
        @DynamicPropertySource
        fun propertySource(register: DynamicPropertyRegistry) {
            register.add("spring.data.mongodb.uri") { mongoContainer.getReplicaSetUrl("biostudies-test") }
            register.add("spring.data.mongodb.database") { "biostudies-test" }
        }
    }
}
