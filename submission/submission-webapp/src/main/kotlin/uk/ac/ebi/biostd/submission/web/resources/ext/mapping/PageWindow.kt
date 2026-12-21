package uk.ac.ebi.biostd.submission.web.resources.ext.mapping

import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable

internal fun Page<*>.previousWindow(): Pageable? = pageable.takeIf { it.offset > 0 }?.previousOrFirst()

internal fun Page<*>.nextWindow(): Pageable? = pageable.takeIf { totalElements - it.offset > it.pageSize }?.next()
