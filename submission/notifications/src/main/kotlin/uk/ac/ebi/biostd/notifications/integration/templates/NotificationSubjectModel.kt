package uk.ac.ebi.biostd.notifications.integration.templates

import uk.ac.ebi.biostd.notifications.integration.model.NotificationTemplate
import uk.ac.ebi.biostd.notifications.integration.model.NotificationTemplateModel

internal class NotificationSubjectTemplate(content: String) : NotificationTemplate<NotificationSubjectModel>(content)

internal class NotificationSubjectModel(
    private val accNo: String,
) : NotificationTemplateModel {
    override fun getParams(): List<Pair<String, String>> =
        listOf(
            "ACC_NO" to accNo,
        )
}
