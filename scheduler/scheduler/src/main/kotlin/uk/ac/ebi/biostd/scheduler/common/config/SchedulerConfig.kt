package uk.ac.ebi.biostd.scheduler.common.config

import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.scheduling.annotation.EnableScheduling
import uk.ac.ebi.biostd.client.cluster.api.ClusterClient
import uk.ac.ebi.biostd.client.cluster.api.SlurmClusterClient
import uk.ac.ebi.biostd.commons.http.slack.NotificationsSender
import uk.ac.ebi.biostd.scheduler.common.config.NotificationsConfig.Companion.PMC_NOTIFICATIONS_SENDER
import uk.ac.ebi.biostd.scheduler.common.config.NotificationsConfig.Companion.SCHEDULER_NOTIFICATIONS_SENDER
import uk.ac.ebi.biostd.scheduler.common.properties.AppProperties
import uk.ac.ebi.biostd.scheduler.pmc.exporter.api.ExporterProperties
import uk.ac.ebi.biostd.scheduler.pmc.exporter.domain.ExporterTrigger
import uk.ac.ebi.biostd.scheduler.pmc.importer.api.PmcProcessorProp
import uk.ac.ebi.biostd.scheduler.pmc.importer.domain.PmcLoaderService
import uk.ac.ebi.biostd.scheduler.releaser.api.SubmissionReleaserProperties
import uk.ac.ebi.biostd.scheduler.releaser.domain.SubmissionReleaserTrigger
import uk.ac.ebi.biostd.scheduler.scheduling.DailyScheduler

@Configuration
@EnableScheduling
@EnableConfigurationProperties(AppProperties::class)
internal class SchedulerConfig {
    @Bean
    fun clusterClient(appProperties: AppProperties): ClusterClient =
        SlurmClusterClient.create(
            appProperties.cluster.sshKey,
            appProperties.cluster.slurmServer,
            appProperties.cluster.logsPath,
            appProperties.cluster.wrapperPath,
        )

    @Bean
    fun loaderService(
        clusterClient: ClusterClient,
        properties: PmcProcessorProp,
        appProperties: AppProperties,
        @Qualifier(PMC_NOTIFICATIONS_SENDER) pmcNotificationsSender: NotificationsSender,
    ): PmcLoaderService = PmcLoaderService(clusterClient, properties, appProperties, pmcNotificationsSender)

    @Bean
    fun submissionReleaserTrigger(
        appProperties: AppProperties,
        clusterClient: ClusterClient,
        releaserProperties: SubmissionReleaserProperties,
        @Qualifier(SCHEDULER_NOTIFICATIONS_SENDER) schedulerNotificationsSender: NotificationsSender,
    ): SubmissionReleaserTrigger = SubmissionReleaserTrigger(appProperties, releaserProperties, clusterClient, schedulerNotificationsSender)

    @Bean
    fun exporterTrigger(
        appProperties: AppProperties,
        clusterClient: ClusterClient,
        exporterProperties: ExporterProperties,
        @Qualifier(PMC_NOTIFICATIONS_SENDER) pmcNotificationsSender: NotificationsSender,
        @Qualifier(SCHEDULER_NOTIFICATIONS_SENDER) schedulerNotificationsSender: NotificationsSender,
    ): ExporterTrigger =
        ExporterTrigger(
            appProperties,
            exporterProperties,
            clusterClient,
            pmcNotificationsSender,
            schedulerNotificationsSender,
        )

    @Bean
    fun scheduler(
        appProperties: AppProperties,
        loaderService: PmcLoaderService,
        exporterTrigger: ExporterTrigger,
        releaserTrigger: SubmissionReleaserTrigger,
    ): DailyScheduler =
        DailyScheduler(
            appProperties.dailyScheduling,
            exporterTrigger,
            loaderService,
            releaserTrigger,
        )
}
