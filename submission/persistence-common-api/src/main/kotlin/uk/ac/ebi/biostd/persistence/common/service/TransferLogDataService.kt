package uk.ac.ebi.biostd.persistence.common.service

import uk.ac.ebi.biostd.persistence.common.model.TransferLog
import uk.ac.ebi.biostd.persistence.common.model.TransferOperation

interface TransferLogDataService {
    fun logTransfer(
        user: String,
        sourceEmail: String,
        targetEmail: String,
        operation: TransferOperation,
    )

    fun findLatest(
        sourceEmail: String,
        targetEmail: String,
        operation: TransferOperation,
    ): TransferLog?
}
