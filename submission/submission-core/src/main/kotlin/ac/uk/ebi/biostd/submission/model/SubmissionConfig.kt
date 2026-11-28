package ac.uk.ebi.biostd.submission.model

import uk.ac.ebi.biostd.extended.model.ExtAttributeDetail
import uk.ac.ebi.biostd.extended.model.StorageMode
import uk.ac.ebi.biostd.integration.SubFormat
import uk.ac.ebi.biostd.io.sources.PreferredSource
import uk.ac.ebi.biostd.model.SubmissionMethod
import uk.ac.ebi.biostd.security.integration.model.api.SecurityUser
import java.io.File

data class SubmissionConfig(
    val submitter: SecurityUser,
    val onBehalfUser: SecurityUser?,
    val attrs: List<ExtAttributeDetail>,
    val storageMode: StorageMode?,
    val silentMode: Boolean,
    val singleJobMode: Boolean,
)

data class SubmissionFilesConfig(
    val files: List<File>?,
    val preferredSources: List<PreferredSource>,
)

sealed class SubmitWebRequest(
    val config: SubmissionConfig,
    val filesConfig: SubmissionFilesConfig,
)

val SubmitWebRequest.method: SubmissionMethod
    get() =
        when (this) {
            is ContentSubmitWebRequest -> SubmissionMethod.PAGE_TAB
            is DraftSubmitWebRequest -> SubmissionMethod.PAGE_TAB
            is FileSubmitWebRequest -> SubmissionMethod.FILE
        }

class ContentSubmitWebRequest(
    val submission: String,
    val format: SubFormat,
    submissionConfig: SubmissionConfig,
    filesConfig: SubmissionFilesConfig,
) : SubmitWebRequest(submissionConfig, filesConfig)

class FileSubmitWebRequest(
    val submission: File,
    submissionConfig: SubmissionConfig,
    filesConfig: SubmissionFilesConfig,
) : SubmitWebRequest(submissionConfig, filesConfig)

class DraftSubmitWebRequest(
    val accNo: String,
    val owner: String,
    submissionConfig: SubmissionConfig,
    filesConfig: SubmissionFilesConfig,
) : SubmitWebRequest(submissionConfig, filesConfig)
