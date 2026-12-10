package uk.ac.ebi.biostd.itest.test.submission.query

import ac.uk.ebi.biostd.persistence.doc.db.data.SubmissionRequestDocDataRepository
import ac.uk.ebi.biostd.persistence.doc.db.reactive.repositories.SubmissionMongoRepository
import ac.uk.ebi.biostd.persistence.doc.model.DocSubmissionRequest
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.assertj.core.api.Assertions.assertThat
import org.bson.types.ObjectId
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.context.annotation.Import
import org.springframework.test.context.junit.jupiter.SpringExtension
import uk.ac.ebi.biostd.api.SubmitParameters
import uk.ac.ebi.biostd.asserts.assertThat
import uk.ac.ebi.biostd.asserts.submitAndWait
import uk.ac.ebi.biostd.asserts.submitMultipartAndWait
import uk.ac.ebi.biostd.client.integration.commons.SubmissionFormat.TSV
import uk.ac.ebi.biostd.client.integration.web.BioWebClient
import uk.ac.ebi.biostd.common.properties.StorageMode
import uk.ac.ebi.biostd.dsl.tsv.line
import uk.ac.ebi.biostd.dsl.tsv.tsv
import uk.ac.ebi.biostd.io.ext.createFile
import uk.ac.ebi.biostd.itest.common.SecurityTestService
import uk.ac.ebi.biostd.itest.entities.SuperUser
import uk.ac.ebi.biostd.itest.entities.TestUser
import uk.ac.ebi.biostd.itest.itest.ITestListener.Companion.storageMode
import uk.ac.ebi.biostd.itest.itest.ITestListener.Companion.tempFolder
import uk.ac.ebi.biostd.itest.itest.getWebClient
import uk.ac.ebi.biostd.model.RequestStatus.SUBMITTED
import uk.ac.ebi.biostd.submission.config.FilePersistenceConfig
import uk.ac.ebi.biostd.util.date.toStringDate
import java.net.URLEncoder.encode
import java.time.Instant
import java.time.OffsetDateTime

@Import(FilePersistenceConfig::class)
@ExtendWith(SpringExtension::class)
@SpringBootTest(webEnvironment = RANDOM_PORT)
class SubmissionListApiTest(
    @param:Autowired val securityTestService: SecurityTestService,
    @param:Autowired val submissionMongoRepository: SubmissionMongoRepository,
    @param:Autowired val requestRepository: SubmissionRequestDocDataRepository,
    @param:LocalServerPort val serverPort: Int,
) {
    private lateinit var superUserClient: BioWebClient
    private lateinit var regularUserClient: BioWebClient

    @BeforeAll
    fun init() =
        runBlocking {
            securityTestService.ensureSequence("S-BSST")
            submissionMongoRepository.deleteAll()

            securityTestService.ensureUserRegistration(SuperUser)
            superUserClient = getWebClient(serverPort, SuperUser)

            securityTestService.ensureUserRegistration(RegularUser)
            regularUserClient = getWebClient(serverPort, RegularUser)

            for (idx in 11..20) {
                assertThat(superUserClient.submitAndWait(getSimpleSubmission(idx), TSV)).isSuccessful()
            }

            val params = SubmitParameters(storageMode = storageMode)
            for (idx in 21..31) {
                val submission = tempFolder.createFile("submission$idx.tsv", getSimpleSubmission(idx))
                assertThat(superUserClient.submitMultipartAndWait(submission, params)).isSuccessful()
            }

            superUserClient.deleteSubmission("LIST-API-31")
        }

    @Test
    fun `13-1 get submission list`() =
        runTest {
            val submissionList = superUserClient.getSubmissions()

            assertThat(submissionList).isNotNull
            assertThat(submissionList).hasSize(15)
        }

    @Test
    fun `13-2 get submission list by accession`() =
        runTest {
            val submissionList =
                superUserClient.getSubmissions(
                    mapOf(
                        "accNo" to "LIST-API-17",
                    ),
                )

            assertThat(submissionList).satisfiesOnlyOnce {
                assertThat(it.accno).isEqualTo("LIST-API-17")
                assertThat(it.title).isEqualTo("Simple Submission 17 - list-api-keyword-17")
                assertThat(it.status).isEqualTo("PROCESSED")
            }
        }

    @Test
    fun `13-3 get direct submission list by accession`() =
        runTest {
            val submissionList =
                superUserClient.getSubmissions(
                    mapOf(
                        "accNo" to "LIST-API-27",
                    ),
                )

            assertThat(submissionList).satisfiesOnlyOnce {
                assertThat(it.accno).isEqualTo("LIST-API-27")
                assertThat(it.title).isEqualTo("Simple Submission 27 - list-api-keyword-27")
                assertThat(it.status).isEqualTo("PROCESSED")
            }
        }

    @Test
    fun `13-4 get submission list by keywords`() =
        runTest {
            val submissionList =
                superUserClient.getSubmissions(
                    mapOf(
                        "keywords" to "list-api-keyword-20",
                    ),
                )

            assertThat(submissionList).satisfiesOnlyOnce {
                assertThat(it.title).contains("list-api-keyword-20")
            }
        }

    @Test
    fun `13-6 get submission list pagination`() =
        runTest {
            val complete = superUserClient.getSubmissions(mapOf("limit" to 20))
            val firstPage = superUserClient.getSubmissions(mapOf("offset" to 0, "limit" to 15))
            val secondPage = superUserClient.getSubmissions(mapOf("offset" to 15, "limit" to 15))

            assertThat(firstPage).hasSize(15)
            assertThat(secondPage).hasSize(5)
            assertThat((firstPage + secondPage).map { it.accno })
                .doesNotHaveDuplicates()
                .containsExactlyElementsOf(complete.map { it.accno })
        }

    @Test
    fun `13-7 get submissions with submission or section title - superUser`() {
        suspend fun assertFound(keywords: String) {
            val submissionList =
                superUserClient.getSubmissions(
                    mapOf(
                        "keywords" to keywords,
                    ),
                )

            assertThat(submissionList)
                .withFailMessage { "Could not find submission using keywords='$keywords'" }
                .satisfiesOnlyOnce {
                    assertThat(it.accno).isEqualTo("SPACE-123")
                    assertThat(it.title).isEqualTo("Submission the title")
                    assertThat(it.status).isEqualTo("PROCESSED")
                }
        }

        runTest {
            val submission =
                tsv {
                    line("Submission", "SPACE-123")
                    line("Title", "Submission hello world")
                    line("ReleaseDate", OffsetDateTime.now().toStringDate())
                    line()

                    line("Study")
                    line("Title", "Submission the title")
                    line()
                }.toString()

            assertThat(superUserClient.submitAndWait(submission, TSV)).isSuccessful()

            assertFound(keywords = "hello world")
            assertFound(keywords = "world")
            assertFound(keywords = "hello")
            assertFound(keywords = "the title")
            assertFound(keywords = "title")
        }
    }

    @Test
    fun `13-8 get submissions with submission or section title - normalUser`() {
        runTest {
            suspend fun assertFound(keywords: String) {
                val submissionList =
                    regularUserClient.getSubmissions(
                        mapOf(
                            "keywords" to keywords,
                        ),
                    )

                assertThat(submissionList)
                    .withFailMessage { "Could not find submission using keywords='$keywords'" }
                    .satisfiesOnlyOnce {
                        assertThat(it.title).isEqualTo("Submission beta gama")
                        assertThat(it.status).isEqualTo("PROCESSED")
                    }
            }

            val submission =
                tsv {
                    line("Submission")
                    line("Title", "Submission alpha omega")
                    line("ReleaseDate", OffsetDateTime.now().toStringDate())
                    line()

                    line("Study")
                    line("Title", "Submission beta gama")
                    line()
                }.toString()

            assertThat(regularUserClient.submitAndWait(submission, TSV)).isSuccessful()

            assertFound(keywords = "alpha omega")
            assertFound(keywords = "alpha")
            assertFound(keywords = "omega")
            assertFound(keywords = "beta gama")
            assertFound(keywords = "beta")
            assertFound(keywords = "gama")
        }
    }

    @Test
    fun `13-9 search submission with spaces`() =
        runTest {
            val submission =
                tsv {
                    line("Submission", "SECT-125")
                    line("Title", "the Submission spaces title")
                    line("ReleaseDate", OffsetDateTime.now().toStringDate())
                    line()

                    line("Study")
                    line("Title", "the Submission spaces title")
                    line()
                }.toString()

            assertThat(superUserClient.submitAndWait(submission, TSV)).isSuccessful()

            val submissionList =
                superUserClient.getSubmissions(
                    mapOf(
                        "keywords" to encode("spaces title", "UTF-8"),
                    ),
                )

            assertThat(submissionList).satisfiesOnlyOnce {
                assertThat(it.accno).isEqualTo("SECT-125")
                assertThat(it.title).isEqualTo("the Submission spaces title")
                assertThat(it.status).isEqualTo("PROCESSED")
            }
        }

    @Test
    fun `13-10 latest updated submission should appear first`() =
        runTest {
            superUserClient.submitAndWait(getSimpleSubmission(19), TSV)

            val submissionList =
                superUserClient.getSubmissions(
                    mapOf("keywords" to "list-api-keyword"),
                )

            assertThat(submissionList.first().accno).isEqualTo("LIST-API-19")
        }

    @Test
    fun `13-12 paginate across active requests and processed submissions`() =
        runTest {
            securityTestService.ensureUserRegistration(PaginationUser)
            val client = getWebClient(serverPort, PaginationUser)
            val processedAccNos = mutableListOf<String>()
            val requestIds = mutableListOf<String>()

            repeat(6) { index ->
                val submission =
                    tsv {
                        line("Submission")
                        line("Title", "Pagination submission ${index + 1}")
                        line("ReleaseDate", "2119-01-01")
                        line()

                        line("Study")
                    }.toString()
                val result = client.submitAndWait(submission, TSV)
                assertThat(result).isSuccessful()
                processedAccNos.add(result.body.accNo)
            }

            // Only one active request fits on page two, so at least one resubmission must be excluded from it.
            val activeAccNos = processedAccNos.take(2) + (1..14).map { "PAGINATION-REQUEST-$it" }
            activeAccNos.forEachIndexed { index, accNo ->
                val time = Instant.parse("2026-01-01T00:00:00Z").plusSeconds(index.toLong())
                val request = activeRequest(accNo, time, newSubmission = index >= 2)
                requestIds.add(request.id.toHexString())
                requestRepository.save(request)
            }

            val complete = client.getSubmissions(mapOf("limit" to 20))
            val firstPage = client.getSubmissions(mapOf("offset" to 0, "limit" to 15))
            val secondPage = client.getSubmissions(mapOf("offset" to 15, "limit" to 15))
            val pagedAccNos = (firstPage + secondPage).map { it.accno }

            assertThat(firstPage).hasSize(15)
            assertThat(secondPage.map { it.status })
                .containsExactly("PROCESSING", "PROCESSED", "PROCESSED", "PROCESSED", "PROCESSED")
            assertThat(pagedAccNos)
                .doesNotHaveDuplicates()
                .containsExactlyInAnyOrderElementsOf((activeAccNos + processedAccNos).toSet())
            assertThat(pagedAccNos).containsExactlyElementsOf(complete.map { it.accno })

            requestRepository.deleteAllById(requestIds)
            processedAccNos.forEach { client.deleteSubmission(it) }
        }

    private fun activeRequest(
        accNo: String,
        time: Instant,
        newSubmission: Boolean,
    ) = DocSubmissionRequest(
        id = ObjectId(),
        accNo = accNo,
        version = 2,
        owner = PaginationUser.email,
        draft =
            """
            {
                "accno": "$accNo",
                "attributes": [{"name": "ReleaseDate", "value": "2119-01-01"}],
                "section": {"type": "Study"}
            }
            """.trimIndent(),
        status = SUBMITTED,
        creationTime = time,
        modificationTime = time,
        newSubmission = newSubmission,
        onBehalfUser = null,
        files = emptyList(),
        preferredSources = emptyList(),
        errors = emptyList(),
        process = null,
    )

    private fun getSimpleSubmission(idx: Int) =
        tsv {
            line("Submission", "LIST-API-$idx")
            line("Title", "Simple Submission $idx - list-api-keyword-$idx")
            line("ReleaseDate", "2119-01-$idx")
            line()
        }.toString()

    object RegularUser : TestUser {
        override val username = "Regular Collection User"
        override val email = "regular-for-listing@ebi.ac.uk"
        override val password = "12345"
        override val superUser = false
        override val storageMode = StorageMode.NFS
    }

    private object PaginationUser : TestUser {
        override val username = "Pagination User"
        override val email = "submission-pagination@ebi.ac.uk"
        override val password = "12345"
        override val superUser = false
        override val storageMode = StorageMode.NFS
    }
}
