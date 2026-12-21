package uk.ac.ebi.biostd.submission.web.resources.ext.mapping

import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.web.util.UriComponentsBuilder
import uk.ac.ebi.biostd.extended.model.ExtLink
import uk.ac.ebi.biostd.extended.model.WebExtPage
import uk.ac.ebi.biostd.submission.domain.extended.ExtLinkListFilesRequest
import java.net.URI

class ExtendedLinkPageMapper(
    private val instanceBase: URI,
) {
    fun asExtPage(
        page: Page<ExtLink>,
        request: ExtLinkListFilesRequest,
    ): WebExtPage<ExtLink> =
        WebExtPage(
            content = page.content,
            totalElements = page.totalElements,
            offset = page.pageable.offset,
            limit = page.pageable.pageSize,
            next = getNext(page, request),
            previous = getPrevious(page, request),
        )

    private fun getPrevious(
        page: Page<ExtLink>,
        request: ExtLinkListFilesRequest,
    ): String? = page.previousWindow()?.let { instanceBase.resolve(asUrl(it, request)).toString() }

    private fun getNext(
        page: Page<ExtLink>,
        request: ExtLinkListFilesRequest,
    ): String? = page.nextWindow()?.let { instanceBase.resolve(asUrl(it, request)).toString() }

    private fun asUrl(
        pageable: Pageable,
        request: ExtLinkListFilesRequest,
    ): String =
        UriComponentsBuilder
            .fromUriString("$instanceBase/internal/submissions/extended/${request.accNo}/linkList/${request.linkListName}")
            .pathSegment()
            .queryParam("offset", pageable.offset)
            .queryParam("limit", pageable.pageSize)
            .encode()
            .build()
            .toUriString()
}
