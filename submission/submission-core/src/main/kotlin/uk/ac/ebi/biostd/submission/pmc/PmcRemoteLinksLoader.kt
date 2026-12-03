package uk.ac.ebi.biostd.submission.pmc

import uk.ac.ebi.biostd.client.cluster.model.Job
import uk.ac.ebi.biostd.common.properties.Mode
import uk.ac.ebi.biostd.submission.domain.submitter.ExecutionArg
import uk.ac.ebi.biostd.submission.domain.submitter.RemoteSubmitterExecutor

class PmcRemoteLinksLoader(
    private val remoteSubmitterExecutor: RemoteSubmitterExecutor,
) {
    suspend fun loadLinks(config: ProcessConfig): Job =
        remoteSubmitterExecutor.executeRemotely(
            buildList {
                add(ExecutionArg("config.limit", config.limit))
                ExecutionArg("config.chunkSize", config.chunkSize)
                config.waitSeconds?.let { ExecutionArg("config.waitSeconds", it) }
            },
            Mode.LOAD_PMC_LINKS,
        )
}
