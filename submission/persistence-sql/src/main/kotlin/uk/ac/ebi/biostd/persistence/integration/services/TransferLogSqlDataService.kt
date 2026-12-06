package uk.ac.ebi.biostd.persistence.integration.services

import uk.ac.ebi.biostd.persistence.common.model.TransferLog
import uk.ac.ebi.biostd.persistence.common.model.TransferOperation
import uk.ac.ebi.biostd.persistence.common.service.TransferLogDataService
import uk.ac.ebi.biostd.persistence.model.DbTransferLog
import uk.ac.ebi.biostd.persistence.repositories.TransferLogDataRepository
import java.time.Instant

internal class TransferLogSqlDataService(
    private val transferLogRepository: TransferLogDataRepository,
) : TransferLogDataService {
    override fun logTransfer(
        user: String,
        sourceEmail: String,
        targetEmail: String,
        operation: TransferOperation,
    ) {
        transferLogRepository.save(DbTransferLog(0, Instant.now(), user, sourceEmail, targetEmail, operation))
    }

    override fun findLatest(
        sourceEmail: String,
        targetEmail: String,
        operation: TransferOperation,
    ): TransferLog? =
        transferLogRepository
            .findFirstBySourceEmailAndTargetEmailAndOperationOrderByTimestampDesc(sourceEmail, targetEmail, operation)
            ?.asTransferLog()
}
