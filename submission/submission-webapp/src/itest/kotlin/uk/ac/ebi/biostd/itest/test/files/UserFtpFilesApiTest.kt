package uk.ac.ebi.biostd.itest.test.files

import kotlinx.coroutines.test.runTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import uk.ac.ebi.biostd.common.properties.StorageMode.FTP
import uk.ac.ebi.biostd.ftp.FtpClient
import uk.ac.ebi.biostd.io.ext.createFile
import uk.ac.ebi.biostd.itest.common.SecurityTestService
import uk.ac.ebi.biostd.itest.entities.TestUser
import uk.ac.ebi.biostd.itest.itest.ITestListener.Companion.tempFolder
import uk.ac.ebi.biostd.itest.itest.getWebClient
import uk.ac.ebi.biostd.security.integration.model.api.FtpUserFolder
import uk.ac.ebi.biostd.submission.config.GeneralConfig.Companion.FTP_IN_CLIENT
import java.nio.file.Files

@SpringBootTest(webEnvironment = RANDOM_PORT)
class UserFtpFilesApiTest(
    @param:Autowired private val securityTestService: SecurityTestService,
    @param:Autowired @param:Qualifier(FTP_IN_CLIENT) private val ftpClient: FtpClient,
    @param:LocalServerPort private val serverPort: Int,
) {
    @Test
    fun `17-12 access FTP user files without a local user folder`() =
        runTest {
            securityTestService.ensureUserRegistration(RemoteFtpUser)
            val userFolder = securityTestService.getSecurityUser(RemoteFtpUser.email).userFolder as FtpUserFolder
            val webClient = getWebClient(serverPort, RemoteFtpUser)
            val file = tempFolder.createFile("ftp-only-17-12.txt", "FTP-only test content")

            val backup = Files.move(userFolder.path, userFolder.path.resolveSibling("${userFolder.path.fileName}.backup"))
            try {
                ftpClient.createFolder(userFolder.relativePath)
                assertThat(ftpClient.directoryExists(userFolder.relativePath)).isTrue()
                assertThat(userFolder.path).doesNotExist()

                try {
                    assertThat(webClient.listUserFiles()).isEmpty()
                    webClient.uploadFile(file)
                    assertThat(webClient.listUserFiles()).extracting<String> { it.name }.containsExactly(file.name)
                    assertThat(webClient.downloadFile(file.name)).hasSameBinaryContentAs(file)
                    assertThat(userFolder.path).doesNotExist()
                } finally {
                    ftpClient.deleteFile(userFolder.relativePath)
                }
            } finally {
                Files.move(backup, userFolder.path)
            }
        }

    private object RemoteFtpUser : TestUser {
        override val username = "Remote FTP User"
        override val email = "remote-ftp-files@ebi.ac.uk"
        override val password = "12345"
        override val superUser = false
        override val storageMode = FTP
    }

    companion object {
        @JvmStatic
        @DynamicPropertySource
        fun configureFtpFilesystemPath(registry: DynamicPropertyRegistry) {
            registry.add("app.security.filesProperties.userFtpDirPath") { tempFolder.resolve("separate-ftp-filesystem").absolutePath }
        }
    }
}
