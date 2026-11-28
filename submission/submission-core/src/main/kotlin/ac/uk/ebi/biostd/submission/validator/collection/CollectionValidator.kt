package ac.uk.ebi.biostd.submission.validator.collection

import uk.ac.ebi.biostd.extended.model.ExtSubmission
import uk.ac.ebi.biostd.persistence.common.exception.CollectionValidationException

interface CollectionValidator {
    @Throws(CollectionValidationException::class)
    suspend fun validate(submission: ExtSubmission)
}
