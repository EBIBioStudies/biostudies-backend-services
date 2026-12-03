package uk.ac.ebi.biostd.scheduler.releaser.domain

import mu.KotlinLogging
import uk.ac.ebi.biostd.client.cluster.api.ClusterClient
import uk.ac.ebi.biostd.client.cluster.model.CoresSpec.FOUR_CORES
import uk.ac.ebi.biostd.client.cluster.model.Job
import uk.ac.ebi.biostd.client.cluster.model.JobSpec
import uk.ac.ebi.biostd.client.cluster.model.MemorySpec.Companion.EIGHT_GB
import uk.ac.ebi.biostd.commons.http.slack.NotificationsSender
import uk.ac.ebi.biostd.commons.http.slack.Report
import uk.ac.ebi.biostd.scheduler.common.SYSTEM_NAME
import uk.ac.ebi.biostd.scheduler.common.properties.AppProperties
import uk.ac.ebi.biostd.scheduler.properties.ReleaserMode
import uk.ac.ebi.biostd.scheduler.properties.ReleaserMode.NOTIFY
import uk.ac.ebi.biostd.scheduler.properties.ReleaserMode.RELEASE
import uk.ac.ebi.biostd.scheduler.properties.SubmissionReleaserProperties
import uk.ac.ebi.biostd.scheduler.releaser.api.SubmissionReleaserProperties as SchedulerReleaserProps

internal const val RELEASER_SUBSYSTEM = "Submission Releaser"

private val logger = KotlinLogging.logger {}

internal class SubmissionReleaserTrigger(
    private val appProperties: AppProperties,
    private val properties: SchedulerReleaserProps,
    private val clusterClient: ClusterClient,
    private val schedulerNotificationsSender: NotificationsSender,
) {
    suspend fun triggerSubmissionReleaser(debugPort: Int? = null): Job {
        logger.info { "triggering submission releaser job" }
        return triggerJob(mode = RELEASE, debugPort)
    }

    suspend fun triggerSubmissionReleaseNotifier(debugPort: Int? = null): Job {
        logger.info { "triggering submission release notifier job" }
        return triggerJob(mode = NOTIFY, debugPort)
    }

    private suspend fun triggerJob(
        mode: ReleaserMode,
        debugPort: Int?,
    ): Job {
        val job = submissionReleaserJob(mode, debugPort)
        schedulerNotificationsSender.send(
            Report(
                SYSTEM_NAME,
                RELEASER_SUBSYSTEM,
                "Triggered $RELEASER_SUBSYSTEM in mode $mode in the cluster job $job.",
            ),
        )

        return job
    }

    private suspend fun submissionReleaserJob(
        mode: ReleaserMode,
        debugPort: Int?,
    ): Job {
        val releaserProperties = getConfigProperties(mode, properties)
        val jobTry =
            clusterClient.triggerJobAsync(
                JobSpec(
                    cores = FOUR_CORES,
                    ram = EIGHT_GB,
                    command = releaserProperties.asCmd(appProperties.appsFolder, debugPort),
                ),
            )

        return jobTry.fold({ it.apply { logger.info { "submitted job $it" } } }, { throw it })
    }

    private fun getConfigProperties(
        mode: ReleaserMode,
        properties: SchedulerReleaserProps,
    ) = SubmissionReleaserProperties.create(
        mode,
        properties.persistence.database,
        properties.persistence.uri,
        properties.rabbitmq.host,
        properties.rabbitmq.user,
        properties.rabbitmq.password,
        properties.rabbitmq.port,
        properties.bioStudies.url,
        properties.bioStudies.user,
        properties.bioStudies.password,
        properties.notificationTimes.firstWarningDays,
        properties.notificationTimes.secondWarningDays,
        properties.notificationTimes.thirdWarningDays,
    )
}
