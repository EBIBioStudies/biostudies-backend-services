package uk.ac.ebi.biostd.notifications.model

class Email(
    val from: String,
    val to: String,
    val subject: String,
    val content: String,
    val html: Boolean = true,
    val bcc: String? = null,
)
