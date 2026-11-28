package ac.uk.ebi.biostd.persistence.doc.service

import ac.uk.ebi.biostd.persistence.doc.db.data.SubmissionDocDataRepository
import ac.uk.ebi.biostd.persistence.doc.model.asBasicSubmission
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import uk.ac.ebi.biostd.model.constants.ProcessingStatus.PROCESSED
import uk.ac.ebi.biostd.persistence.common.model.BasicSubmission
import uk.ac.ebi.biostd.persistence.common.service.CollectionDataService

class CollectionMongoDataService(
    private val submissionDocDataRepository: SubmissionDocDataRepository,
) : CollectionDataService {
    override fun findCollectionsByAccessTags(tags: List<String>): Flow<BasicSubmission> =
        submissionDocDataRepository
            .getByAccNoInAndVersionGreaterThanAndSectionType(tags, 0, COLLECTION_SECTION_TYPE)
            .map { it.asBasicSubmission(PROCESSED) }

    companion object {
        const val COLLECTION_SECTION_TYPE = "Project"
    }
}
