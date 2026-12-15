package uk.ac.ebi.biostd.pmc

import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import uk.ac.ebi.biostd.client.cluster.model.Job
import uk.ac.ebi.biostd.security.integration.model.api.SecurityUser
import uk.ac.ebi.biostd.submission.converters.BioUser
import uk.ac.ebi.biostd.submission.pmc.PmcLinksProcessor
import uk.ac.ebi.biostd.submission.pmc.PmcRemoteLinksLoader
import uk.ac.ebi.biostd.submission.pmc.ProcessConfig
import uk.ac.ebi.biostd.submission.pmc.ProcessingResult

@RestController
@RequestMapping("/internal/pmc")
class PmcResource(
    private val pmcLinksProcessor: PmcLinksProcessor,
    private val pmcRemoteLinksLoader: PmcRemoteLinksLoader,
) {
    @PostMapping("/loadLinks")
    suspend fun loadLinks(
        @RequestBody request: LoadRequest,
        @BioUser user: SecurityUser,
    ): List<ProcessingResult> = pmcLinksProcessor.loadSubmissions(request.config, user, request.accNos)

    @PostMapping("/loadDbLinks")
    suspend fun loadDbLinks(
        @RequestBody request: LoadFromDbRequest,
        @BioUser user: SecurityUser,
    ): List<ProcessingResult> = pmcLinksProcessor.loadFromDb(request.config, user)

    @PostMapping("/loadLinksRemotly")
    suspend fun loadLinksRemotly(
        @RequestBody request: LoadFromDbRequest,
    ): Job = pmcRemoteLinksLoader.loadLinks(request.config)
}

data class LoadRequest(
    val accNos: List<String>,
    val config: ProcessConfig,
)

data class LoadFromDbRequest(
    val config: ProcessConfig,
)
