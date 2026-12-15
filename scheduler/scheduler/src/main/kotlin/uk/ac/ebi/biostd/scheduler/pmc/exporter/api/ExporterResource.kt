package uk.ac.ebi.biostd.scheduler.pmc.exporter.api

import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseBody
import org.springframework.web.bind.annotation.RestController
import uk.ac.ebi.biostd.client.cluster.model.Job
import uk.ac.ebi.biostd.scheduler.pmc.exporter.domain.ExporterTrigger

@RestController
@RequestMapping("/internal/api/exporter")
internal class ExporterResource(
    private val exporterTrigger: ExporterTrigger,
) {
    @PostMapping("/public")
    @ResponseBody
    suspend fun exportPublicSubmissions(
        @RequestParam(required = false) debugPort: Int?,
    ): Job = exporterTrigger.triggerPublicExport(debugPort)

    @PostMapping("/pmc")
    @ResponseBody
    suspend fun exportPmcSubmissions(
        @RequestParam(required = false) debugPort: Int?,
    ): Job = exporterTrigger.triggerPmcExport(debugPort)

    @PostMapping("/pmc/update-view")
    @ResponseBody
    suspend fun pmcViewUpdate(
        @RequestParam(required = false) debugPort: Int?,
    ): Job = exporterTrigger.triggerPmcViewUpdate(debugPort)
}
