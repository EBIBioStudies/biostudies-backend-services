package uk.ac.ebi.biostd.scheduler.pmc.exporter.service

import io.github.glytching.junit.extension.folder.TemporaryFolder
import io.github.glytching.junit.extension.folder.TemporaryFolderExtension
import io.mockk.clearAllMocks
import io.mockk.coEvery
import io.mockk.every
import io.mockk.impl.annotations.MockK
import io.mockk.junit5.MockKExtension
import io.mockk.mockkStatic
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import uk.ac.ebi.biostd.client.dto.ExtSubPageQuery
import uk.ac.ebi.biostd.client.extensions.getExtSubmissionsAsSequence
import uk.ac.ebi.biostd.client.integration.web.BioWebClient
import uk.ac.ebi.biostd.dsl.json.jsonArray
import uk.ac.ebi.biostd.dsl.json.jsonObj
import uk.ac.ebi.biostd.extended.mapping.to.ToSubmissionMapper
import uk.ac.ebi.biostd.integration.SerializationService
import uk.ac.ebi.biostd.integration.SubFormat.Companion.JSON_PRETTY
import uk.ac.ebi.biostd.scheduler.pmc.exporter.config.ApplicationProperties
import uk.ac.ebi.biostd.scheduler.pmc.exporter.config.BioStudies
import uk.ac.ebi.biostd.test.basicExtSubmission
import java.nio.file.Paths

@ExtendWith(MockKExtension::class, TemporaryFolderExtension::class)
class PublicOnlyExporterServiceTest(
    private val tempFolder: TemporaryFolder,
    @MockK private val bioWebClient: BioWebClient,
    @MockK private val serializationService: SerializationService,
    @MockK private val toSubmissionMapper: ToSubmissionMapper,
) {
    private val testInstance =
        PublicOnlyExporterService(bioWebClient, testProperties(), serializationService, toSubmissionMapper)

    @AfterEach
    fun afterEach() = clearAllMocks()

    @BeforeEach
    fun beforeEach() {
        mockBioWebClient()
        mockSerializationService()
    }

    @Test
    fun `export public submissions`() {
        testInstance.exportPublicSubmissions()

        val output = Paths.get("${tempFolder.root.path}/publicOnlyStudies.json").toFile()
        val expectedJson =
            jsonObj {
                "submissions" to
                    jsonArray(
                        jsonObj {
                            "accNo" to "S-TEST123"
                        },
                    )
            }

        assertThat(output.exists()).isTrue
        assertThat(Paths.get("${tempFolder.root.path}/publicOnlyStudies_temp.json").toFile().exists()).isFalse
        assertThat(output.readText()).isEqualToIgnoringWhitespace(expectedJson.toString())
    }

    private fun mockBioWebClient() {
        mockkStatic("uk.ac.ebi.biostd.client.extensions.BioWebClientExtKt")
        every {
            bioWebClient.getExtSubmissionsAsSequence(eq(ExtSubPageQuery(released = true, limit = 1)))
        } returns sequenceOf(basicExtSubmission)
    }

    private fun mockSerializationService() {
        val serializedSubmission = jsonObj { "accNo" to "S-TEST123" }

        coEvery {
            serializationService.serializeSubmission(
                toSubmissionMapper.toSimpleSubmission(basicExtSubmission),
                JSON_PRETTY,
            )
        } returns serializedSubmission.toString()
    }

    private fun testProperties() =
        ApplicationProperties().apply {
            this.fileName = "publicOnlyStudies"
            this.outputPath = tempFolder.root.path

            this.bioStudies =
                BioStudies().apply {
                    url = "http://localhost:8080"
                    user = "admin_user@ebi.ac.uk"
                    password = "123456"
                }
        }
}
