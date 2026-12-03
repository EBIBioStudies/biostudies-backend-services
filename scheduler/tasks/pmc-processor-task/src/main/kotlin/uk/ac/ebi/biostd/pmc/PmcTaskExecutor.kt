package uk.ac.ebi.biostd.pmc

import kotlinx.coroutines.runBlocking
import mu.KotlinLogging
import org.springframework.beans.factory.getBean
import org.springframework.context.ApplicationContext
import org.springframework.context.ApplicationContextAware
import uk.ac.ebi.biostd.commons.http.slack.Alert
import uk.ac.ebi.biostd.commons.http.slack.NotificationsSender
import uk.ac.ebi.biostd.commons.http.slack.Report
import uk.ac.ebi.biostd.pmc.load.PmcFileLoader
import uk.ac.ebi.biostd.pmc.process.PmcProcessor
import uk.ac.ebi.biostd.pmc.submit.PmcSubmitter
import uk.ac.ebi.biostd.scheduler.properties.PmcImporterProperties
import uk.ac.ebi.biostd.scheduler.properties.PmcMode
import uk.ac.ebi.biostd.scheduler.properties.PmcMode.LOAD
import uk.ac.ebi.biostd.scheduler.properties.PmcMode.PROCESS
import uk.ac.ebi.biostd.scheduler.properties.PmcMode.SUBMIT
import uk.ac.ebi.biostd.scheduler.properties.PmcMode.SUBMIT_SINGLE

private const val SYSTEM = "PMC_PROCESSOR"
private val logger = KotlinLogging.logger {}

class PmcTaskExecutor(
    private val props: PmcImporterProperties,
    private val notificationSender: NotificationsSender,
) : ApplicationContextAware {
    private lateinit var context: ApplicationContext

    override fun setApplicationContext(context: ApplicationContext) {
        this.context = context
    }

    /**
     * Run the application by validating the mode, note that beans are not directly injected to avoid loaded when they
     * are not needed.
     */
    @Suppress("TooGenericExceptionCaught")
    fun run() {
        runCatching { runProcess(props.mode) }.fold({ onSuccess() }, { onError(it) })
    }

    private fun onError(it: Throwable) =
        runBlocking {
            logger.error(it) { "Error executing pmc task, mode = ${props.mode} " }
            notificationSender.send(
                Alert(
                    SYSTEM,
                    props.mode.description,
                    "Error executing process",
                    it.message,
                ),
            )
        }

    private fun onSuccess() =
        runBlocking {
            notificationSender.send(
                Report(
                    SYSTEM,
                    props.mode.description,
                    "Process was completed successfully",
                ),
            )
        }

    private fun runProcess(mode: PmcMode) {
        when (mode) {
            LOAD -> context.getBean<PmcFileLoader>().loadFile(props.loadFolder, props.loadFile)
            PROCESS -> context.getBean<PmcProcessor>().processAll(props.sourceFile)
            SUBMIT -> context.getBean<PmcSubmitter>().submitAll(props.sourceFile, props.limit, props.batchSize)
            SUBMIT_SINGLE -> context.getBean<PmcSubmitter>().submitSingle(requireNotNull(props.submissionId))
        }
    }
}
