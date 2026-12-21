package uk.ac.ebi.biostd.itest.test.submission.query

import ac.uk.ebi.biostd.persistence.doc.db.reactive.repositories.SubmissionMongoRepository
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Nested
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
import uk.ac.ebi.biostd.client.dto.ExtSubPageQuery
import uk.ac.ebi.biostd.client.integration.commons.SubmissionFormat.TSV
import uk.ac.ebi.biostd.client.integration.web.BioWebClient
import uk.ac.ebi.biostd.common.properties.StorageMode
import uk.ac.ebi.biostd.coroutines.waitUntil
import uk.ac.ebi.biostd.dsl.tsv.line
import uk.ac.ebi.biostd.dsl.tsv.tsv
import uk.ac.ebi.biostd.io.ext.createFile
import uk.ac.ebi.biostd.itest.common.SecurityTestService
import uk.ac.ebi.biostd.itest.entities.SuperUser
import uk.ac.ebi.biostd.itest.entities.TestUser
import uk.ac.ebi.biostd.itest.itest.ITestListener.Companion.storageMode
import uk.ac.ebi.biostd.itest.itest.ITestListener.Companion.tempFolder
import uk.ac.ebi.biostd.itest.itest.getWebClient
import uk.ac.ebi.biostd.model.RequestStatus.INVALID
import uk.ac.ebi.biostd.persistence.common.model.AccessType.ADMIN
import uk.ac.ebi.biostd.submission.config.FilePersistenceConfig
import uk.ac.ebi.biostd.util.date.toStringDate
import java.net.URLEncoder.encode
import java.time.OffsetDateTime
import kotlin.time.Duration.Companion.seconds

@Import(FilePersistenceConfig::class)
@ExtendWith(SpringExtension::class)
@SpringBootTest(webEnvironment = RANDOM_PORT)
class SubmissionListApiTest(
    @param:Autowired val securityTestService: SecurityTestService,
    @param:Autowired val submissionMongoRepository: SubmissionMongoRepository,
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
    fun `13-13 extended submissions report the requested offset`() =
        runTest {
            val query =
                ExtSubPageQuery(
                    limit = 5,
                    fromRTime = OffsetDateTime.parse("2119-01-11T00:00:00Z"),
                    toRTime = OffsetDateTime.parse("2119-01-16T00:00:00Z").minusSeconds(1),
                )
            val complete = superUserClient.getExtSubmissions(query)

            val page = superUserClient.getExtSubmissions(query.copy(offset = 1, limit = 2))

            assertThat(complete.totalElements).isEqualTo(5)
            val accNos = complete.content.map { it.accNo }
            assertThat(accNos).containsExactlyInAnyOrderElementsOf((11..15).map { "LIST-API-$it" })
            assertThat(page.content.map { it.accNo }).containsExactlyElementsOf(accNos.subList(1, 3))
            assertThat(page.offset).isEqualTo(1L)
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

    @Nested
    @SpringBootTest(webEnvironment = RANDOM_PORT, properties = ["app.asyncMode=true"])
    inner class SubmissionListWithAsyncValidation(
        @param:LocalServerPort private val asyncServerPort: Int,
    ) {
        @Test
        fun `13-12 paginate across active requests and processed submissions`() =
            runTest {
                val collection = "PaginationApiCollection"
                val project =
                    tsv {
                        line("Submission", collection)
                        line("AccNoTemplate", "!{S-LIST-PAGE}")
                        line("ReleaseDate", "2119-01-01")
                        line()
                        line("Project")
                    }.toString()
                assertThat(superUserClient.submitAndWait(project, TSV)).isSuccessful()
                securityTestService.ensureUserRegistration(PaginationUser)
                superUserClient.grantPermission(PaginationUser.email, collection, ADMIN.name)
                val client = getWebClient(asyncServerPort, PaginationUser)

                fun submission(accNo: String) =
                    tsv {
                        line("Submission", accNo)
                        line("AttachTo", collection)
                        line("Title", "Pagination submission")
                        line("ReleaseDate", "2119-01-01")
                        line()
                        line("Study")
                    }.toString()

                suspend fun submitInvalid(accNo: String) {
                    val submission =
                        tsv {
                            line("Submission", accNo)
                            line("AttachTo", collection)
                            line("Title", "Invalid pagination submission")
                            line("ReleaseDate", "2119-01-01")
                            line()
                            line("Study")
                            line()
                            line("File", "missing_file.txt")
                        }.toString()
                    val request = client.submit(submission, TSV)
                    waitUntil(timeout = 10.seconds) {
                        client.getSubmissionRequestStatus(request.accNo, request.version) == INVALID
                    }
                }

                val resubmittedAccNo = "LIST-PAGE-01"
                assertThat(client.submitAndWait(submission(resubmittedAccNo), TSV)).isSuccessful()
                assertThat(client.submitAndWait(submission("LIST-PAGE-02"), TSV)).isSuccessful()
                assertThat(client.submitAndWait(submission("LIST-PAGE-03"), TSV)).isSuccessful()

                // Reuse one persisted accession to check that its invalid update appears only once in the list.
                submitInvalid(resubmittedAccNo)
                submitInvalid("LIST-PAGE-04")
                submitInvalid("LIST-PAGE-05")

                val complete = client.getSubmissions(mapOf("limit" to 10))
                val completeAccNos = complete.map { it.accno }
                assertThat(complete.map { it.status })
                    .containsExactly("INVALID", "INVALID", "INVALID", "PROCESSED", "PROCESSED", "PROCESSED")
                assertThat(completeAccNos.take(3)).containsExactlyInAnyOrder(resubmittedAccNo, "LIST-PAGE-04", "LIST-PAGE-05")
                assertThat(completeAccNos.drop(3)).containsExactly("LIST-PAGE-03", "LIST-PAGE-02", collection)

                val pages =
                    listOf(0, 2, 4).map { offset ->
                        client.getSubmissions(mapOf("offset" to offset, "limit" to 2)).map { it.accno }
                    }
                assertThat(pages.map { it.size }).containsExactly(2, 2, 2)
                assertThat(pages.flatten()).containsExactlyElementsOf(completeAccNos)

                listOf(1 to 3, 3 to 4, 7 to 2).forEach { (offset, limit) ->
                    val page = client.getSubmissions(mapOf("offset" to offset, "limit" to limit))
                    assertThat(page.map { it.accno })
                        .describedAs("offset=%s, limit=%s", offset, limit)
                        .containsExactlyElementsOf(completeAccNos.drop(offset).take(limit))
                }
            }
    }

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
