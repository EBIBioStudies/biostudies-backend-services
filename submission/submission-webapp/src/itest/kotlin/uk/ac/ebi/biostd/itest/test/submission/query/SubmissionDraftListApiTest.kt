package uk.ac.ebi.biostd.itest.test.submission.query

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.context.annotation.Import
import org.springframework.test.context.junit.jupiter.SpringExtension
import uk.ac.ebi.biostd.client.integration.web.BioWebClient
import uk.ac.ebi.biostd.common.properties.StorageMode
import uk.ac.ebi.biostd.dsl.json.jsonObj
import uk.ac.ebi.biostd.itest.common.SecurityTestService
import uk.ac.ebi.biostd.itest.entities.TestUser
import uk.ac.ebi.biostd.itest.itest.getWebClient
import uk.ac.ebi.biostd.model.WebSubmissionDraft
import uk.ac.ebi.biostd.submission.config.FilePersistenceConfig
import uk.ac.ebi.biostd.util.collections.second
import uk.ac.ebi.biostd.util.collections.third

@Import(FilePersistenceConfig::class)
@ExtendWith(SpringExtension::class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SubmissionDraftListApiTest(
    @param:Autowired val securityTestService: SecurityTestService,
    @param:LocalServerPort val serverPort: Int,
) {
    private lateinit var webClient: BioWebClient
    private lateinit var testDrafts: List<WebSubmissionDraft>

    @BeforeAll
    fun init() =
        runBlocking {
            securityTestService.ensureUserRegistration(DraftUser)
            webClient = getWebClient(serverPort, DraftUser)
            testDrafts = createDrafts()
        }

    @Test
    fun `23-1 get draft by key`() =
        runTest {
            val draft = webClient.getSubmissionDraft(testDrafts.first().key)
            assertDraft(testDrafts.first().key, "ABC-0", draft)
        }

    @Test
    fun `23-2 get drafts without pagination`() =
        runTest {
            val drafts = webClient.getAllSubmissionDrafts()

            assertThat(drafts).hasSize(3)
            drafts.forEachIndexed { idx, draft -> assertDraft(drafts[idx].key, "ABC-$idx", draft) }
        }

    @Test
    fun `23-3 get drafts with pagination`() =
        runTest {
            val page1 = webClient.getAllSubmissionDrafts(offset = 0, limit = 2)
            val page2 = webClient.getAllSubmissionDrafts(offset = 2, limit = 2)

            assertThat(page1).hasSize(2)
            assertDraft(testDrafts.first().key, "ABC-0", page1.first())
            assertDraft(testDrafts.second().key, "ABC-1", page1.second())

            assertThat(page2).hasSize(1)
            assertDraft(testDrafts.third().key, "ABC-2", page2.first())
        }

    @Test
    fun `23-4 get drafts with an offset that is not a multiple of the limit`() =
        runTest {
            val baseline = webClient.getAllSubmissionDrafts(offset = 0, limit = 3)

            val page = webClient.getAllSubmissionDrafts(offset = 1, limit = 2)

            assertThat(baseline).hasSize(3)
            assertThat(page.map { it.key }).containsExactlyElementsOf(baseline.drop(1).map { it.key })
        }

    private suspend fun createDrafts(): List<WebSubmissionDraft> {
        val drafts = mutableListOf<WebSubmissionDraft>()

        for (idx in 0..2) {
            val pageTab =
                jsonObj {
                    "accno" to "ABC-$idx"
                    "type" to "Study"
                }.toString()

            drafts.add(webClient.createSubmissionDraft(pageTab))
        }

        return drafts.toList()
    }

    private fun assertDraft(
        key: String,
        accNo: String,
        draft: WebSubmissionDraft,
    ) {
        assertThat(draft.key).isEqualTo(key)
        assertThat(draft.content.toString().contains(accNo)).isTrue
    }

    object DraftUser : TestUser {
        override val username = "Draft Super User"
        override val email = "draft-biostudies-mgmt@ebi.ac.uk"
        override val password = "12345"
        override val superUser = true
        override val storageMode = StorageMode.NFS
    }
}
