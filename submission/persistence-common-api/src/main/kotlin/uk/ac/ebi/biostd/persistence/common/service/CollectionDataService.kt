package uk.ac.ebi.biostd.persistence.common.service

import kotlinx.coroutines.flow.Flow
import uk.ac.ebi.biostd.persistence.common.model.BasicSubmission

interface CollectionDataService {
    fun findCollectionsByAccessTags(tags: List<String>): Flow<BasicSubmission>
}
