package uk.ac.ebi.biostd.scheduler.pmc.exporter.service

import com.fasterxml.jackson.core.JsonEncoding.UTF8
import com.fasterxml.jackson.core.JsonFactory
import com.fasterxml.jackson.core.JsonGenerator
import com.fasterxml.jackson.core.util.DefaultPrettyPrinter
import kotlinx.coroutines.runBlocking
import mu.KotlinLogging
import uk.ac.ebi.biostd.client.dto.ExtSubPageQuery
import uk.ac.ebi.biostd.client.extensions.getExtSubmissionsAsSequence
import uk.ac.ebi.biostd.client.integration.web.BioWebClient
import uk.ac.ebi.biostd.extended.mapping.to.ToSubmissionMapper
import uk.ac.ebi.biostd.extended.model.ExtSubmission
import uk.ac.ebi.biostd.extended.model.isCollection
import uk.ac.ebi.biostd.integration.SerializationService
import uk.ac.ebi.biostd.integration.SubFormat.Companion.JSON_PRETTY
import uk.ac.ebi.biostd.scheduler.pmc.exporter.config.ApplicationProperties
import java.nio.file.Files
import java.nio.file.Paths
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

private val logger = KotlinLogging.logger {}
internal const val SUBMISSIONS = "submissions"

class PublicOnlyExporterService(
    private val bioWebClient: BioWebClient,
    private val appProperties: ApplicationProperties,
    private val serializationService: SerializationService,
    private val toSubmissionMapper: ToSubmissionMapper,
) {
    private lateinit var jsonWriter: JsonGenerator

    fun exportPublicSubmissions() {
        startExportFile()
        writeSubmissions()
        closeExportFile()
    }

    private fun startExportFile() {
        logger.info { "Exporting public submissions" }
        jsonWriter = jsonWriter()
        jsonWriter.writeStartObject()
        jsonWriter.writeArrayFieldStart(SUBMISSIONS)
    }

    private fun writeSubmissions() {
        bioWebClient
            .getExtSubmissionsAsSequence(ExtSubPageQuery(released = true, limit = 1))
            .filter { it.isCollection.not() }
            .forEach(::writeSubmission)
    }

    private fun writeSubmission(extSubmission: ExtSubmission) =
        runBlocking {
            logger.info { "Exporting public submission '${extSubmission.accNo}'" }
            val simpleSubmission = toSubmissionMapper.toSimpleSubmission(extSubmission)
            jsonWriter.writeRawValue(serializationService.serializeSubmission(simpleSubmission, JSON_PRETTY))
        }

    private fun closeExportFile() {
        val fileName = appProperties.fileName
        val output = Paths.get(appProperties.outputPath)

        jsonWriter.writeEndArray()
        jsonWriter.close()
        Files.move(output.resolve("${fileName}_temp.json"), output.resolve("$fileName.json"), REPLACE_EXISTING)
    }

    private fun jsonWriter(): JsonGenerator {
        val outputPath = Paths.get("${appProperties.outputPath}/${appProperties.fileName}_temp.json")
        Files.deleteIfExists(outputPath)

        return JsonFactory().createGenerator(outputPath.toFile(), UTF8).apply {
            prettyPrinter = DefaultPrettyPrinter()
        }
    }
}
