package uk.ac.ebi.biostd.persistence.common.request

import org.springframework.data.domain.Pageable
import java.time.OffsetDateTime

data class PageRequest(
    val limit: Int = 15,
    val offset: Long = 0,
) {
    fun asDataPageRequest(): Pageable = OffsetBasedPageRequest.fromOffsetAndLimit(offset, limit)
}

sealed interface SubmissionFilter {
    val limit: Int
    val offset: Long

    fun asPageable(): Pageable = OffsetBasedPageRequest.fromOffsetAndLimit(offset, limit)
}

data class SimpleFilter(
    val rTimeFrom: OffsetDateTime?,
    val rTimeTo: OffsetDateTime?,
    val collection: String?,
    val released: Boolean?,
    override val limit: Int = 15,
    override val offset: Long = 0,
) : SubmissionFilter

data class SubmissionListFilter(
    val filterUser: String,
    val findAnyAccNo: Boolean = false,
    val accNo: String? = null,
    val adminCollections: List<String>? = null,
    val notIncludeAccNo: Set<String> = emptySet(),
    override val limit: Int = 15,
    override val offset: Long = 0,
) : SubmissionFilter
