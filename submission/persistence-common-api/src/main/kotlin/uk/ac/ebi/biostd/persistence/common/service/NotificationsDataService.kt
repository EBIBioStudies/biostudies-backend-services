package uk.ac.ebi.biostd.persistence.common.service

import uk.ac.ebi.biostd.persistence.common.model.SubmissionRT

interface NotificationsDataService {
    fun saveRtNotification(
        accNo: String,
        ticketId: String,
    ): SubmissionRT

    fun updateRtNotification(accNo: String): SubmissionRT

    fun findTicketId(accNo: String): String?
}
