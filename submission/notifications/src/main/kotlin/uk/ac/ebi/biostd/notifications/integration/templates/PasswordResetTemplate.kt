package uk.ac.ebi.biostd.notifications.integration.templates

import uk.ac.ebi.biostd.notifications.integration.model.NotificationTemplate
import uk.ac.ebi.biostd.notifications.integration.model.NotificationTemplateModel

internal class PasswordResetTemplate(
    templateContent: String,
) : NotificationTemplate<PasswordResetModel>(templateContent)

internal class PasswordResetModel(
    private val mailto: String,
    private val activationLink: String,
    private val username: String,
) : NotificationTemplateModel {
    override fun getParams(): List<Pair<String, String>> = listOf("USERNAME" to username, "URL" to activationLink, "MAILTO" to mailto)
}
