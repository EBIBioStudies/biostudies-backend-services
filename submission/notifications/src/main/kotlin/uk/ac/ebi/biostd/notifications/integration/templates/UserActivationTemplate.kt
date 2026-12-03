package uk.ac.ebi.biostd.notifications.integration.templates

import uk.ac.ebi.biostd.notifications.integration.model.NotificationTemplate
import uk.ac.ebi.biostd.notifications.integration.model.NotificationTemplateModel

internal class UserActivationTemplate(
    templateContent: String,
) : NotificationTemplate<UserActivationModel>(templateContent)

internal class UserActivationModel(
    private val mailto: String,
    private val activationLink: String,
    private val username: String,
    private val activationCode: String,
) : NotificationTemplateModel {
    override fun getParams(): List<Pair<String, String>> =
        listOf("USERNAME" to username, "URL" to activationLink, "MAILTO" to mailto, "ACTIVATIONCODE" to activationCode)
}
