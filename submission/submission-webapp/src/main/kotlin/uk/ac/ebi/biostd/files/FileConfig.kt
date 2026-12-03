package uk.ac.ebi.biostd.files

import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import uk.ac.ebi.biostd.files.service.FileServiceFactory
import uk.ac.ebi.biostd.files.web.common.FilesMapper
import uk.ac.ebi.biostd.ftp.FtpClient
import uk.ac.ebi.biostd.submission.config.GeneralConfig.Companion.FTP_IN_CLIENT

@Configuration
class FileConfig {
    @Bean
    fun fileMapper() = FilesMapper()

    @Bean
    fun fileServiceFactory(
        @Qualifier(FTP_IN_CLIENT) ftpClient: FtpClient,
    ) = FileServiceFactory(ftpClient)
}
