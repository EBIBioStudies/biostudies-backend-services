package uk.ac.ebi.biostd.itest.test.submission.query

import kotlinx.coroutines.test.runTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.context.annotation.Import
import org.springframework.test.context.junit.jupiter.SpringExtension
import org.springframework.web.util.UriComponentsBuilder
import uk.ac.ebi.biostd.asserts.assertThat
import uk.ac.ebi.biostd.asserts.submitAndWait
import uk.ac.ebi.biostd.client.dto.ExtSubPageQuery
import uk.ac.ebi.biostd.client.integration.commons.SubmissionFormat.TSV
import uk.ac.ebi.biostd.dsl.tsv.line
import uk.ac.ebi.biostd.dsl.tsv.tsv
import uk.ac.ebi.biostd.itest.common.SecurityTestService
import uk.ac.ebi.biostd.itest.entities.SuperUser
import uk.ac.ebi.biostd.itest.itest.getWebClient
import uk.ac.ebi.biostd.submission.config.FilePersistenceConfig
import java.time.OffsetDateTime

@Import(FilePersistenceConfig::class)
@ExtendWith(SpringExtension::class)
@SpringBootTest(webEnvironment = RANDOM_PORT)
class ExtendedSubmissionLinksApiTest(
    @param:Autowired private val securityTestService: SecurityTestService,
    @param:LocalServerPort private val serverPort: Int,
) {
    @Test
    fun `13-14 extended submission links follow the requested offset window`() =
        runTest {
            securityTestService.ensureUserRegistration(SuperUser)
            val client = getWebClient(serverPort, SuperUser)
            val collection =
                tsv {
                    line("Submission", COLLECTION)
                    line("AccNoTemplate", "!{S-EXT-PAGE}")
                    line("ReleaseDate", "2120-01-01")
                    line()
                    line("Project")
                }.toString()
            assertThat(client.submitAndWait(collection, TSV)).isSuccessful()

            val accessions = (1..5).map { "EXT-PAGE-LINKS-$it" }
            accessions.forEach { accNo ->
                val submission =
                    tsv {
                        line("Submission", accNo)
                        line("AttachTo", COLLECTION)
                        line("ReleaseDate", "2120-02-01")
                        line()
                        line("Study")
                    }.toString()
                assertThat(client.submitAndWait(submission, TSV)).isSuccessful()
            }

            val query =
                ExtSubPageQuery(
                    limit = 2,
                    offset = 1,
                    fromRTime = OffsetDateTime.parse("2120-02-01T00:00:00Z"),
                    toRTime = OffsetDateTime.parse("2120-02-01T23:59:59Z"),
                    released = false,
                    collection = COLLECTION,
                )
            val first = client.getExtSubmissions(query.copy(offset = 0))
            val middle = client.getExtSubmissions(query)
            val last = client.getExtSubmissions(query.copy(offset = 3))
            val partial = client.getExtSubmissions(query.copy(offset = 4, limit = 3))

            assertThat(first.totalElements).isEqualTo(5)
            assertThat(first.content).hasSize(2)
            assertThat(first.previous).isNull()
            assertLink(first.next, query.copy(offset = 2))

            assertThat(middle.content).hasSize(2)
            assertThat(middle.offset).isEqualTo(1L)
            assertLink(middle.previous, query.copy(offset = 0))
            assertLink(middle.next, query.copy(offset = 3))

            assertThat(last.content).hasSize(2)
            assertThat(last.next).isNull()
            assertLink(last.previous, query)

            assertThat(partial.content).hasSize(1)
            assertThat(partial.next).isNull()
            assertLink(partial.previous, query.copy(limit = 3))
        }

    private fun assertLink(
        url: String?,
        expected: ExtSubPageQuery,
    ) {
        assertThat(url).isNotNull()
        val uri = UriComponentsBuilder.fromUriString(requireNotNull(url)).build()
        assertThat(uri.path).endsWith("/submissions/extended")
        assertThat(uri.queryParams.getFirst("offset")).isEqualTo(expected.offset.toString())
        assertThat(uri.queryParams.getFirst("limit")).isEqualTo(expected.limit.toString())
        assertThat(uri.queryParams.getFirst("fromRTime")).isEqualTo(expected.fromRTime?.toInstant()?.toString())
        assertThat(uri.queryParams.getFirst("toRTime")).isEqualTo(expected.toRTime?.toInstant()?.toString())
        assertThat(uri.queryParams.getFirst("released")).isEqualTo(expected.released.toString())
        assertThat(uri.queryParams.getFirst("collection")).isEqualTo(expected.collection)
    }

    private companion object {
        const val COLLECTION = "ExtendedPaginationCollection"
    }
}
