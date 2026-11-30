package uk.ac.ebi.biostd.io.config

import uk.ac.ebi.biostd.fire.client.integration.web.FireClient
import uk.ac.ebi.biostd.ftp.FtpClient
import uk.ac.ebi.biostd.io.builder.FilesSourceListBuilder
import uk.ac.ebi.biostd.paths.SubmissionFolderResolver
import uk.ac.ebi.biostd.persistence.common.service.SubmissionFilesPersistenceService

class FilesSourceConfig(
    private val submissionFolderResolver: SubmissionFolderResolver,
    private val fireClient: FireClient,
    private val filesRepository: SubmissionFilesPersistenceService,
    private val ftpInClient: FtpClient,
    private val ftpOutClient: FtpClient,
) {
    fun filesSourceListBuilder(): FilesSourceListBuilder = filesSourceListBuilder

    private val filesSourceListBuilder by lazy {
        FilesSourceListBuilder(
            submissionFolderResolver,
            fireClient,
            userFtpClient = ftpInClient,
            submissionFtpClient = ftpOutClient,
            filesRepository = filesRepository,
        )
    }
}
