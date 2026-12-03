package uk.ac.ebi.biostd.persistence.integration.services

import uk.ac.ebi.biostd.persistence.common.model.SubmissionRT
import uk.ac.ebi.biostd.persistence.common.service.NotificationsDataService
import uk.ac.ebi.biostd.persistence.model.DbSubmissionRT
import uk.ac.ebi.biostd.persistence.repositories.SubmissionRtRepository
import java.time.Instant

internal class NotificationsSqlDataService(
    private val submissionRtRepository: SubmissionRtRepository,
) : NotificationsDataService {
    override fun saveRtNotification(
        accNo: String,
        ticketId: String,
    ): SubmissionRT = submissionRtRepository.save(DbSubmissionRT(accNo, ticketId, Instant.now()))

    override fun updateRtNotification(accNo: String): SubmissionRT {
        val notification = submissionRtRepository.getByAccNo(accNo)
        notification.lastModified = Instant.now()
        return submissionRtRepository.save(notification)
    }

    override fun findTicketId(accNo: String): String? = submissionRtRepository.findByAccNo(accNo)?.ticketId
}
