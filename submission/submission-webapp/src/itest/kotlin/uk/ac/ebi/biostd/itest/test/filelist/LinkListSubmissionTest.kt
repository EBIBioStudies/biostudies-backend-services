package uk.ac.ebi.biostd.itest.test.filelist

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertNotNull
import org.junit.jupiter.api.extension.ExtendWith
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.context.annotation.Import
import org.springframework.test.context.junit.jupiter.SpringExtension
import uk.ac.ebi.biostd.api.SubmitParameters
import uk.ac.ebi.biostd.asserts.assertThat
import uk.ac.ebi.biostd.asserts.submitAndWait
import uk.ac.ebi.biostd.asserts.submitMultipartAndWait
import uk.ac.ebi.biostd.client.dto.ExtPageRequest
import uk.ac.ebi.biostd.client.integration.commons.SubmissionFormat.JSON
import uk.ac.ebi.biostd.client.integration.commons.SubmissionFormat.TSV
import uk.ac.ebi.biostd.client.integration.web.BioWebClient
import uk.ac.ebi.biostd.dsl.json.jsonArray
import uk.ac.ebi.biostd.dsl.json.jsonObj
import uk.ac.ebi.biostd.dsl.tsv.line
import uk.ac.ebi.biostd.dsl.tsv.tsv
import uk.ac.ebi.biostd.extended.model.ExtSubmission
import uk.ac.ebi.biostd.extended.model.FireFile
import uk.ac.ebi.biostd.extended.model.NfsFile
import uk.ac.ebi.biostd.extended.model.createNfsFile
import uk.ac.ebi.biostd.io.ext.createFile
import uk.ac.ebi.biostd.io.ext.md5
import uk.ac.ebi.biostd.io.ext.size
import uk.ac.ebi.biostd.io.sources.PreferredSource.SUBMISSION
import uk.ac.ebi.biostd.itest.common.SecurityTestService
import uk.ac.ebi.biostd.itest.entities.SuperUser
import uk.ac.ebi.biostd.itest.itest.ITestListener.Companion.enableFire
import uk.ac.ebi.biostd.itest.itest.ITestListener.Companion.storageMode
import uk.ac.ebi.biostd.itest.itest.ITestListener.Companion.submissionPath
import uk.ac.ebi.biostd.itest.itest.ITestListener.Companion.tempFolder
import uk.ac.ebi.biostd.itest.itest.getWebClient
import uk.ac.ebi.biostd.paths.FILES_PATH
import uk.ac.ebi.biostd.persistence.common.service.SubmissionPersistenceQueryService
import uk.ac.ebi.biostd.submission.config.FilePersistenceConfig
import uk.ac.ebi.biostd.submission.domain.extended.ExtSubmissionQueryService
import uk.ac.ebi.biostd.util.collections.second
import uk.ac.ebi.biostd.util.date.toStringDate
import java.io.File
import java.nio.file.Paths
import java.time.OffsetDateTime

@Import(FilePersistenceConfig::class)
@ExtendWith(SpringExtension::class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class LinkListSubmissionTest(
    @param:LocalServerPort val serverPort: Int,
    @param:Autowired val securityTestService: SecurityTestService,
    @param:Autowired val extSubQueryService: ExtSubmissionQueryService,
    @param:Autowired val submissionRepository: SubmissionPersistenceQueryService,
) {
    private lateinit var webClient: BioWebClient

    @BeforeAll
    fun init(): Unit =
        runBlocking {
            securityTestService.ensureUserRegistration(SuperUser)
            securityTestService.ensureSequence("S-BSST")

            webClient = getWebClient(serverPort, SuperUser)
        }

    @Test
    fun `32-1 TSV submission with link list`() =
        runTest {
            val releaseDate = OffsetDateTime.now().toStringDate()
            val submission =
                tsv {
                    line("Submission", "S-LLT311")
                    line("Title", "TSV Submission With Link List")
                    line("ReleaseDate", releaseDate)
                    line()

                    line("Study", "SECT-001")
                    line("Link List", "LinkList.tsv")
                    line()
                }.toString()

            val linksList =
                tempFolder.createFile(
                    "LinkList.tsv",
                    tsv {
                        line("Links", "Type")
                        line("IHECRE00000919.1", "EpiRR")
                        line()
                    }.toString(),
                )

            val parameters = SubmitParameters(storageMode = storageMode)
            val files = listOf(linksList)
            assertThat(webClient.submitMultipartAndWait(submission, TSV, parameters, files)).isSuccessful()
            assertPageTabFiles(accNo = "S-LLT311", linkListName = "LinkList")
            assertReferencedLinks(accNo = "S-LLT311", linkListName = "LinkList")

            val savedSubmission = submissionRepository.getExtByAccNo("S-LLT311")
            val jsonPageTab = submissionPath.resolve("${savedSubmission.relPath}/S-LLT311.json")
            assertThat(jsonPageTab).hasContent(
                """
                {
                  "accno" : "S-LLT311",
                  "attributes" : [ {
                    "name" : "Title",
                    "value" : "TSV Submission With Link List"
                  }, {
                    "name" : "ReleaseDate",
                    "value" : "$releaseDate"
                  } ],
                  "section" : {
                    "accno" : "SECT-001",
                    "type" : "Study",
                    "attributes" : [ {
                      "name" : "Link List",
                      "value" : "LinkList.json"
                    } ]
                  },
                  "type" : "submission"
                }
                """.trimIndent(),
            )

            val tsvPageTab = submissionPath.resolve("${savedSubmission.relPath}/S-LLT311.tsv")
            assertThat(tsvPageTab).hasContent(
                """
                Submission	S-LLT311
                Title	TSV Submission With Link List
                ReleaseDate	$releaseDate

                Study	SECT-001
                Link List	LinkList.tsv
                """.trimIndent(),
            )

            val jsonLinkListPageTab = submissionPath.resolve("${savedSubmission.relPath}/$FILES_PATH/LinkList.json")
            assertThat(jsonLinkListPageTab).hasContent(
                """
                [{"url":"IHECRE00000919.1","attributes":[{"name":"Type","value":"EpiRR"}]}]
                """.trimIndent(),
            )

            val tsvLinkListPageTab = submissionPath.resolve("${savedSubmission.relPath}/$FILES_PATH/LinkList.tsv")
            assertThat(tsvLinkListPageTab).hasContent(
                """
                Links	Type
                IHECRE00000919.1	EpiRR
                """.trimIndent(),
            )
        }

    @Test
    fun `32-2 JSON submission with link list`() =
        runTest {
            val submission =
                jsonObj {
                    "accno" to "S-LLT312"
                    "attributes" to
                        jsonArray({
                            "name" to "Title"
                            "value" to "JSON Submission With Link List"
                        }, {
                            "name" to "ReleaseDate"
                            "value" to OffsetDateTime.now().toStringDate()
                        })
                    "section" to {
                        "accno" to "SECT-001"
                        "type" to "Study"
                        "attributes" to
                            jsonArray(
                                {
                                    "name" to "Title"
                                    "value" to "Root Section"
                                },
                                {
                                    "name" to "Link List"
                                    "value" to "LinkList.json"
                                },
                            )
                    }
                }.toString()

            val linksList =
                tempFolder.createFile(
                    "LinkList.json",
                    jsonArray({
                        "url" to "IHECRE00000919.1"
                        "attributes" to
                            jsonArray(
                                {
                                    "name" to "Type"
                                    "value" to "EpiRR"
                                },
                            )
                    }).toString(),
                )

            val parameters = SubmitParameters(storageMode = storageMode)
            val files = listOf(linksList)
            assertThat(webClient.submitMultipartAndWait(submission, JSON, parameters, files)).isSuccessful()
            assertPageTabFiles(accNo = "S-LLT312", linkListName = "LinkList")
            assertReferencedLinks(accNo = "S-LLT312", linkListName = "LinkList")
        }

    @Test
    fun `32-3 resubmission modifying links`() =
        runTest {
            val subV1 =
                tsv {
                    line("Submission", "S-LLT313")
                    line("Title", "Resubmission With Links Modification")
                    line("ReleaseDate", OffsetDateTime.now().toStringDate())
                    line()

                    line("Study", "SECT-001")
                    line("Link List", "LinkList.tsv")
                    line()
                }.toString()

            val linksListV1 =
                tempFolder.createFile(
                    "LinkList.tsv",
                    tsv {
                        line("Links", "Type")
                        line("IHECRE00000919.1", "EpiRR")
                        line()
                    }.toString(),
                )

            val parameters = SubmitParameters(storageMode = storageMode)
            assertThat(webClient.submitMultipartAndWait(subV1, TSV, parameters, listOf(linksListV1))).isSuccessful()
            linksListV1.delete()
            assertPageTabFiles(accNo = "S-LLT313", linkListName = "LinkList")
            assertReferencedLinks(accNo = "S-LLT313", linkListName = "LinkList")

            val subV2 =
                tsv {
                    line("Submission", "S-LLT313")
                    line("Title", "Resubmission With Links Modification")
                    line("ReleaseDate", OffsetDateTime.now().toStringDate())
                    line()

                    line("Study", "SECT-001")
                    line("Link List", "LinkList.tsv")
                    line()
                }.toString()

            val linksListV2 =
                tempFolder.createFile(
                    "LinkList.tsv",
                    tsv {
                        line("Links", "Type")
                        line("ABC123.456", "Updated 1")
                        line("DEF789.01", "Updated 2")
                        line()
                    }.toString(),
                )

            webClient.uploadFile(linksListV2)
            assertThat(webClient.submitAndWait(subV2, TSV)).isSuccessful()

            val extSubV2 = submissionRepository.getExtByAccNo("S-LLT313")
            assertThat(extSubV2.version).isEqualTo(2)

            val links = extSubQueryService.getReferencedLinks(accNo = "S-LLT313", linkListName = "LinkList").links
            assertThat(links).hasSize(2)
            assertThat(links.first().url).isEqualTo("ABC123.456")
            assertThat(links.second().url).isEqualTo("DEF789.01")
        }

    @Test
    fun `32-4 resubmission reusing link list`() =
        runTest {
            val subV1 =
                tsv {
                    line("Submission", "S-LLT314")
                    line("Title", "Submission With Metadata")
                    line("ReleaseDate", OffsetDateTime.now().toStringDate())
                    line()

                    line("Study", "SECT-001")
                    line("Link List", "LinkList.tsv")
                    line()
                }.toString()

            val linksListV1 =
                tempFolder.createFile(
                    "LinkList.tsv",
                    tsv {
                        line("Links", "Type")
                        line("IHECRE00000919.1", "EpiRR")
                        line()
                    }.toString(),
                )

            val paramsV1 = SubmitParameters(storageMode = storageMode)
            assertThat(webClient.submitMultipartAndWait(subV1, TSV, paramsV1, listOf(linksListV1))).isSuccessful()
            linksListV1.delete()
            assertPageTabFiles(accNo = "S-LLT314", linkListName = "LinkList")
            assertReferencedLinks(accNo = "S-LLT314", linkListName = "LinkList")

            val subV2 =
                tsv {
                    line("Submission", "S-LLT314")
                    line("Title", "Resubmission With Metadata Update")
                    line("ReleaseDate", OffsetDateTime.now().toStringDate())
                    line()

                    line("Study", "SECT-001")
                    line("Link List", "LinkList.tsv")
                    line()
                }.toString()

            val paramsV2 = SubmitParameters(preferredSources = listOf(SUBMISSION), storageMode = storageMode)
            assertThat(webClient.submitAndWait(subV2, TSV, paramsV2)).isSuccessful()

            val extSubV2 = submissionRepository.getExtByAccNo("S-LLT314")
            assertThat(extSubV2.version).isEqualTo(2)
            assertPageTabFiles(accNo = "S-LLT314", linkListName = "LinkList")
            assertReferencedLinks(accNo = "S-LLT314", linkListName = "LinkList")
        }

    @Test
    fun `32-5 link list pagination links`() =
        runTest {
            val submission =
                tsv {
                    line("Submission")
                    line("Title", "Empty AccNo")
                    line("ReleaseDate", OffsetDateTime.now().toStringDate())
                    line()

                    line("Study")
                    line("Link List", "LinkList-32-5.tsv")
                    line()
                }.toString()

            val linkList =
                tsv {
                    line("Links", "GEN")
                    line("Link391", "391")
                    line("Link392", "392")
                    line("Link393", "393")
                    line("Link394", "394")
                    line("Link395", "395")
                }.toString()

            webClient.uploadFiles(
                listOf(
                    tempFolder.createFile("LinkList-32-5.tsv", linkList),
                ),
            )

            val response = webClient.submitAndWait(submission, TSV)
            assertThat(response).isSuccessful()

            val accNo = response.body.accNo
            val links = webClient.getLinkListLinks(accNo, "LinkList-32-5", ExtPageRequest(limit = 1, offset = 0))
            assertThat(links.content).hasSize(1)
            assertThat(links.content.first().url).isEqualTo("Link391")

            val otherLinks = webClient.getLinkListLinks(accNo, "LinkList-32-5", ExtPageRequest(limit = 2, offset = 1))
            assertThat(otherLinks.content).hasSize(2)
            assertThat(otherLinks.content.first().url).isEqualTo("Link392")
            assertThat(otherLinks.content.second().url).isEqualTo("Link393")
            val path = "/submissions/extended/$accNo/linkList/LinkList-32-5"
            assertThat(otherLinks.offset).isEqualTo(1L)
            assertThat(otherLinks.previous).endsWith("$path?offset=0&limit=2")
            assertThat(otherLinks.next).endsWith("$path?offset=3&limit=2")

            val last = webClient.getLinkListLinks(accNo, "LinkList-32-5", ExtPageRequest(limit = 2, offset = 3))
            assertThat(last.content.map { it.url }).containsExactly("Link394", "Link395")
            assertThat(last.previous).endsWith("$path?offset=1&limit=2")
            assertThat(last.next).isNull()
        }

    @Test
    fun `32-6 Link list reused by sections and elements are de-duplicated`() =
        runTest {
            val submission =
                tsv {
                    line("Submission", "S-LLT326")
                    line("Title", "Shared Link List")
                    line("ReleaseDate", OffsetDateTime.now().toStringDate())
                    line()

                    line("Study")
                    line("Link List", "shared-link-list.tsv")
                    line()

                    line("Experiment")
                    line("Link List", "shared-link-list.tsv")
                    line()
                }.toString()
            val linkList =
                tsv {
                    line("Links", "Type")
                    line("https://example.org/1", "ABC")
                    line("https://example.org/1", "ABC")
                    line("https://example.org/1", "DEF")
                    line("https://example.org/2", "GHI")
                }.toString()

            webClient.uploadFiles(listOf(tempFolder.createFile("shared-link-list.tsv", linkList)))
            assertThat(webClient.submitAndWait(submission, TSV)).isSuccessful()

            val extSub = webClient.getExtByAccNo("S-LLT326")
            val linksPage = webClient.getLinkListLinks("S-LLT326", "shared-link-list", ExtPageRequest())
            val links = linksPage.content
            assertThat(links).hasSize(3)
            assertThat(linksPage.totalElements).isEqualTo(3)

            val duplicated = links.filter { it.url == "https://example.org/1" }
            assertThat(duplicated).hasSize(2)
            assertThat(duplicated.map { it.attributes.first().value }).containsExactlyInAnyOrder("ABC", "DEF")

            val unique = links.firstOrNull { it.url == "https://example.org/2" }
            assertNotNull(unique)
            assertThat(unique.attributes.first().value).isEqualTo("GHI")

            val pageTabPath = submissionPath.resolve(extSub.relPath).resolve(FILES_PATH)
            assertThat(pageTabPath.resolve("shared-link-list.tsv")).hasContent(
                """
                Links	Type
                https://example.org/1	ABC
                https://example.org/1	DEF
                https://example.org/2	GHI
                """.trimIndent(),
            )
            assertThat(pageTabPath.resolve("shared-link-list.json")).hasContent(
                """
                [{"url":"https://example.org/1","attributes":[{"name":"Type","value":"ABC"}]},{"url":"https://example.org/1","attributes":[{"name":"Type","value":"DEF"}]},{"url":"https://example.org/2","attributes":[{"name":"Type","value":"GHI"}]}]
                """.trimIndent(),
            )
        }

    private suspend fun assertReferencedLinks(
        accNo: String,
        linkListName: String,
    ) {
        val refLinks = extSubQueryService.getReferencedLinks(accNo, linkListName).links
        assertThat(refLinks).hasSize(1)
        assertThat(refLinks.first().url).isEqualTo("IHECRE00000919.1")
        assertThat(refLinks.first().attributes).hasSize(1)
        val attribute = refLinks.first().attributes.first()
        assertThat(attribute.name).isEqualTo("Type")
        assertThat(attribute.value).isEqualTo("EpiRR")
    }

    private suspend fun assertPageTabFiles(
        accNo: String,
        linkListName: String,
    ) {
        val createdSub = submissionRepository.getExtByAccNo(accNo)
        val subFolder = "$submissionPath/${createdSub.relPath}"

        if (enableFire) {
            assertFireSubFiles(createdSub, accNo, subFolder)
            assertFireLinkListFiles(createdSub, linkListName, subFolder)
        } else {
            val submissionTabFiles = createdSub.pageTabFiles
            assertThat(submissionTabFiles).hasSize(2)
            assertThat(submissionTabFiles).isEqualTo(submissionNfsTabFiles(accNo, subFolder))

            val fileListTabFiles = createdSub.section.linkList!!.pageTabFiles
            assertThat(fileListTabFiles).hasSize(2)
            assertThat(fileListTabFiles).isEqualTo(linkListNfsTabFiles(linkListName, subFolder))
        }

        assertThat(Paths.get("$subFolder/Files/$linkListName.json")).exists()
        assertThat(Paths.get("$subFolder/Files/$linkListName.tsv")).exists()

        assertThat(Paths.get("$subFolder/${createdSub.accNo}.json")).exists()
        assertThat(Paths.get("$subFolder/${createdSub.accNo}.tsv")).exists()
    }

    private fun assertFireSubFiles(
        submission: ExtSubmission,
        accNo: String,
        subFolder: String,
    ) {
        val submissionTabFiles = submission.pageTabFiles
        assertThat(submissionTabFiles).hasSize(2)

        val jsonTabFile = submissionTabFiles.first() as FireFile
        val jsonFile = File("$subFolder/$accNo.json")
        assertThat(jsonTabFile.filePath).isEqualTo("$accNo.json")
        assertThat(jsonTabFile.relPath).isEqualTo("$accNo.json")
        assertThat(jsonTabFile.fireId).isNotNull()
        assertThat(jsonTabFile.md5).isEqualTo(jsonFile.md5())
        assertThat(jsonTabFile.size).isEqualTo(jsonFile.size())

        val tsvTabFile = submissionTabFiles.second() as FireFile
        val tsvFile = File("$subFolder/$accNo.tsv")
        assertThat(tsvTabFile.filePath).isEqualTo("$accNo.tsv")
        assertThat(tsvTabFile.relPath).isEqualTo("$accNo.tsv")
        assertThat(tsvTabFile.fireId).isNotNull()
        assertThat(tsvTabFile.md5).isEqualTo(tsvFile.md5())
        assertThat(tsvTabFile.size).isEqualTo(tsvFile.size())
    }

    private fun assertFireLinkListFiles(
        sub: ExtSubmission,
        linkListName: String,
        subFolder: String,
    ) {
        val linkListTabFiles = sub.section.linkList!!.pageTabFiles
        assertThat(linkListTabFiles).hasSize(2)

        val jsonTabFile = linkListTabFiles.first() as FireFile
        val jsonFile = File("$subFolder/Files/$linkListName.json")
        assertThat(jsonTabFile.filePath).isEqualTo("$linkListName.json")
        assertThat(jsonTabFile.relPath).isEqualTo("Files/$linkListName.json")
        assertThat(jsonTabFile.fireId).isNotNull()
        assertThat(jsonTabFile.md5).isEqualTo(jsonFile.md5())
        assertThat(jsonTabFile.size).isEqualTo(jsonFile.size())

        val tsvTabFile = linkListTabFiles.second() as FireFile
        val tsvFile = File("$subFolder/Files/$linkListName.tsv")
        assertThat(tsvTabFile.filePath).isEqualTo("$linkListName.tsv")
        assertThat(tsvTabFile.relPath).isEqualTo("Files/$linkListName.tsv")
        assertThat(tsvTabFile.fireId).isNotNull()
        assertThat(tsvTabFile.md5).isEqualTo(tsvFile.md5())
        assertThat(tsvTabFile.size).isEqualTo(tsvFile.size())
    }

    private fun submissionNfsTabFiles(
        accNo: String,
        subFolder: String,
    ): List<NfsFile> {
        val jsonPath = "$subFolder/$accNo.json"
        val tsvPath = "$subFolder/$accNo.tsv"
        return listOf(
            createNfsFile("$accNo.json", "$accNo.json", File(jsonPath)),
            createNfsFile("$accNo.tsv", "$accNo.tsv", File(tsvPath)),
        )
    }

    private fun linkListNfsTabFiles(
        fileListName: String,
        subFolder: String,
    ): List<NfsFile> {
        val jsonName = "$fileListName.json"
        val tsvName = "$fileListName.tsv"
        val jsonFile = File(subFolder).resolve("Files/$jsonName")
        val tsvFile = File(subFolder).resolve("Files/$tsvName")

        return listOf(
            createNfsFile(jsonName, "Files/$jsonName", jsonFile),
            createNfsFile(tsvName, "Files/$tsvName", tsvFile),
        )
    }
}
