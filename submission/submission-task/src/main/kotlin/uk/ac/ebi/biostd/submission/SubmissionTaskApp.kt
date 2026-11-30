package uk.ac.ebi.biostd.submission

import kotlinx.coroutines.runBlocking
import mu.KotlinLogging
import org.springframework.boot.CommandLineRunner
import org.springframework.boot.SpringApplication
import org.springframework.boot.SpringBootConfiguration
import org.springframework.boot.WebApplicationType
import org.springframework.boot.autoconfigure.EnableAutoConfiguration
import org.springframework.boot.builder.SpringApplicationBuilder
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.context.properties.bind.Bindable
import org.springframework.boot.context.properties.bind.Binder
import org.springframework.context.ConfigurableApplicationContext
import org.springframework.context.annotation.Import
import org.springframework.core.env.Environment
import uk.ac.ebi.biostd.common.properties.ApplicationProperties
import uk.ac.ebi.biostd.common.properties.Mode.CLEAN_UP_USER_SPACE
import uk.ac.ebi.biostd.common.properties.Mode.HANDLE_REQUEST
import uk.ac.ebi.biostd.common.properties.Mode.LOAD_PMC_LINKS
import uk.ac.ebi.biostd.common.properties.Mode.NOTIFY_USER_SPACE_CLEAN_UP
import uk.ac.ebi.biostd.common.properties.Mode.POST_PROCESS_ALL
import uk.ac.ebi.biostd.common.properties.Mode.POST_PROCESS_CLEAN_UP
import uk.ac.ebi.biostd.common.properties.Mode.POST_PROCESS_DOI
import uk.ac.ebi.biostd.common.properties.Mode.POST_PROCESS_INNER_FILES
import uk.ac.ebi.biostd.common.properties.Mode.POST_PROCESS_PAGETAB_FILES
import uk.ac.ebi.biostd.common.properties.Mode.POST_PROCESS_SINGLE
import uk.ac.ebi.biostd.common.properties.Mode.POST_PROCESS_STATS
import uk.ac.ebi.biostd.common.properties.TaskProperties
import uk.ac.ebi.biostd.model.SubmissionId
import uk.ac.ebi.biostd.submission.config.SubmissionConfig
import uk.ac.ebi.biostd.submission.domain.cleanup.LocalUserSpaceCleanUpService
import uk.ac.ebi.biostd.submission.domain.postprocessing.LocalPostProcessingService
import uk.ac.ebi.biostd.submission.domain.submitter.ExtSubmissionSubmitter
import uk.ac.ebi.biostd.submission.pmc.PmcLinksProcessor
import uk.ac.ebi.biostd.submission.pmc.ProcessConfig
import kotlin.system.exitProcess

@SpringBootConfiguration
@EnableAutoConfiguration
@EnableConfigurationProperties(value = [ApplicationProperties::class, TaskProperties::class])
@Import(value = [SubmissionConfig::class, DynamicProperties::class, Execute::class])
class SubmissionTaskApp

@Suppress("SpreadOperator")
fun main(args: Array<String>) {
    SpringApplicationBuilder(SubmissionTaskApp::class.java)
        .web(WebApplicationType.NONE)
        .run(*args)
}

private val logger = KotlinLogging.logger {}

class DynamicProperties(
    val environment: Environment,
) {
    fun submissions(): List<SubmissionId> {
        val binder = Binder.get(environment)
        return binder
            .bind("submissions", Bindable.listOf(SubmissionId::class.java))
            .orElseThrow { IllegalStateException("submissions property not found") }
    }

    fun userEmail(): String {
        val binder = Binder.get(environment)
        return binder
            .bind("email", String::class.java)
            .orElseThrow { IllegalStateException("email property not found") }
    }

    fun pmcConfig(): ProcessConfig {
        val binder = Binder.get(environment)
        return binder
            .bind("config", ProcessConfig::class.java)
            .orElseThrow { IllegalStateException("config property not found") }
    }
}

@Suppress("LongParameterList", "TooManyFunctions")
class Execute(
    private val properties: TaskProperties,
    private val dynamicProperties: DynamicProperties,
    private val context: ConfigurableApplicationContext,
    private val submissionSubmitter: ExtSubmissionSubmitter,
    private val userSpaceCleanUpService: LocalUserSpaceCleanUpService,
    private val submissionPostProcessingService: LocalPostProcessingService,
    private val pmcLinksProcessor: PmcLinksProcessor,
) : CommandLineRunner {
    override fun run(vararg args: String): Nothing {
        logger.info { "Starting submission task command line runner. args: '${args.joinToString()}'" }
        runBlocking {
            when (properties.taskMode) {
                HANDLE_REQUEST -> handleRequest()
                POST_PROCESS_ALL -> postProcessAll()
                POST_PROCESS_SINGLE -> postProcessSingle()
                POST_PROCESS_STATS -> postProcessStats()
                POST_PROCESS_INNER_FILES -> postProcessInnerFiles()
                POST_PROCESS_PAGETAB_FILES -> postProcessPagetabFiles()
                POST_PROCESS_DOI -> postProcessDoi()
                POST_PROCESS_CLEAN_UP -> postProcessCleanUp()
                LOAD_PMC_LINKS -> loadLinks()
                NOTIFY_USER_SPACE_CLEAN_UP -> sendUserSpaceCleanUpNotifications()
                CLEAN_UP_USER_SPACE -> cleanUpUserSpace()
            }
            exitProcess(SpringApplication.exit(context))
        }
    }

    private suspend fun loadLinks() {
        pmcLinksProcessor.loadFromDb(dynamicProperties.pmcConfig())
    }

    private suspend fun postProcessSingle() {
        dynamicProperties.submissions().forEach { submissionPostProcessingService.postProcess(it.accNo) }
    }

    private suspend fun postProcessStats() {
        dynamicProperties.submissions().forEach { submissionPostProcessingService.calculateStats(it.accNo) }
    }

    private suspend fun postProcessInnerFiles() {
        dynamicProperties.submissions().forEach { submissionPostProcessingService.indexSubmissionInnerFiles(it.accNo) }
    }

    private suspend fun postProcessPagetabFiles() {
        dynamicProperties
            .submissions()
            .forEach { submissionPostProcessingService.generateFallbackPageTabFiles(it.accNo) }
    }

    private suspend fun postProcessDoi() {
        dynamicProperties.submissions().forEach { submissionPostProcessingService.generateDoi(it.accNo) }
    }

    private suspend fun postProcessCleanUp() {
        dynamicProperties.submissions().forEach { submissionPostProcessingService.cleanUpFiles(it.accNo) }
    }

    private suspend fun handleRequest() {
        logger.info { "Handling submission requests --------------------------------------------------" }
        dynamicProperties.submissions().forEach { runProcess(it.accNo, it.version) }
        logger.info { "Completed handling submission requests ----------------------------------------" }
    }

    private suspend fun postProcessAll() {
        logger.info { "Started post processing all submissions ----------------------------------------" }
        submissionPostProcessingService.postProcessAll()
        logger.info { "Finished post processing all submissions ---------------------------------------" }
    }

    private suspend fun sendUserSpaceCleanUpNotifications() {
        logger.info { "Started sending user space cleanup notifications--------------------------------" }
        userSpaceCleanUpService.sendNotifications()
        logger.info { "Finished sending user space cleanup notifications--------------------------------" }
    }

    private suspend fun cleanUpUserSpace() {
        logger.info { "Started users space cleanup" }
        userSpaceCleanUpService.cleanUpUserSpaces()
        logger.info { "Finished users space cleanup" }
    }

    private suspend fun runProcess(
        accNo: String,
        version: Int,
    ) {
        runCatching {
            logger.info { "Running ${properties.taskMode} for submission '$accNo', version : '$version'" }
            submissionSubmitter.handleRequest(accNo, version)
            logger.info { "Command line ${properties.taskMode} completed for submission '$accNo', version : '$version'" }
        }.onFailure {
            logger.info(it) { "Failed to process submission '$accNo', version : '$version'" }
        }
    }
}
