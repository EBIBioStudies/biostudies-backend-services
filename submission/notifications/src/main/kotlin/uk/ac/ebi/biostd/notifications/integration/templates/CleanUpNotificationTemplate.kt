package uk.ac.ebi.biostd.notifications.integration.templates

import uk.ac.ebi.biostd.notifications.integration.model.NotificationTemplate
import uk.ac.ebi.biostd.notifications.integration.model.NotificationTemplateModel

internal class CleanUpNotificationTemplate(
    templateContent: String,
) : NotificationTemplate<CleanUpNotificationModel>(templateContent)

internal class CleanUpNotificationModel(
    private val username: String,
    private val lastActivityDate: String,
    private val cleanUpDate: String,
) : NotificationTemplateModel {
    override fun getParams(): List<Pair<String, String>> =
        listOf(
            "USERNAME" to username,
            "LAST_ACTIVITY_DATE" to lastActivityDate,
            "CLEAN_UP_DATE" to cleanUpDate,
        )
}
