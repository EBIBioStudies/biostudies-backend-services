package ac.uk.ebi.biostd.submission.validator.collection

import org.springframework.beans.factory.BeanFactory
import uk.ac.ebi.biostd.base.ifFalse
import uk.ac.ebi.biostd.extended.model.ExtSubmission
import uk.ac.ebi.biostd.extended.model.isCollection
import uk.ac.ebi.biostd.persistence.common.exception.CollectionValidationException
import uk.ac.ebi.biostd.persistence.common.service.SubmissionMetaQueryService

class CollectionValidationService(
    private val beanFactory: BeanFactory,
    private val queryService: SubmissionMetaQueryService,
) {
    suspend fun executeCollectionValidators(submission: ExtSubmission) =
        submission.isCollection.ifFalse {
            submission
                .collections
                .mapNotNull { loadCollection(it.accNo).validator }
                .forEach { validate(it, submission) }
        }

    private suspend fun loadCollection(accNo: String) = queryService.getBasicCollection(accNo)

    @Throws(CollectionValidationException::class)
    private suspend fun validate(
        validator: String,
        submission: ExtSubmission,
    ): Unit = loadValidator(validator).validate(submission)

    private fun loadValidator(name: String) = beanFactory.getBean(name, CollectionValidator::class.java)
}
