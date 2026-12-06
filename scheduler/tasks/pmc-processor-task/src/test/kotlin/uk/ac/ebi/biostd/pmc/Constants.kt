package uk.ac.ebi.biostd.pmc

import ac.uk.ebi.pmc.persistence.docs.SubmissionDocument
import ac.uk.ebi.pmc.persistence.docs.SubmissionStatus
import uk.ac.ebi.biostd.dsl.json.jsonArray
import uk.ac.ebi.biostd.dsl.json.jsonObj
import uk.ac.ebi.biostd.model.Attribute
import uk.ac.ebi.biostd.util.date.toStringDate
import java.time.Instant
import java.time.OffsetDateTime

const val FILE1_CONTENT = "that is the content"
const val FILE2_CONTENT = "that is another the content"
const val FILE3_PATH = "/8901234/file3.txt"
const val ERROR_ACC_NO = "S-EPMC8901234"
const val ERROR_SOURCE_FILE = "sourceFile2"

const val FILE1_NAME = "file1.txt"
const val FILE2_NAME = "file2.txt"
const val URL_FILE1_FILES_SERVER = "/files/getFileStream/PMC1234567?filename=file1.txt"
const val URL_FILE2_FILES_SERVER = "/files/getFileStream/PMC1234567?filename=file2.txt"
const val URL_FILE3_FILES_SERVER = "/files/getFileStream/PMC8901234?filename=file3.txt"
internal const val SUB_ERROR_TEXT = "Submission\tS-456ERROR\tPublic\n\nStudy\n\nLinks"
internal const val ACC_NO = "S-123SUCCESS"
internal val SUB_ATTRIBUTES = listOf(Attribute("Title", "Submission title"), Attribute("ReleaseDate", "2020-01-01"))

val submissionBody =
    jsonObj {
        "accno" to "S-EPMC1234567"
        "attributes" to
            jsonArray({
                "name" to "ReleaseDate"
                "value" to OffsetDateTime.now().toStringDate()
            })
        "section" to
            jsonObj {
                "type" to "Study"
                "files" to
                    jsonArray(
                        jsonObj {
                            "path" to "file1.txt"
                            "size" to "10"
                            "type" to "file"
                        },
                    )
                "subsections" to
                    jsonArray(
                        jsonObj {
                            "type" to "Publication"
                            "files" to
                                jsonArray(
                                    jsonObj {
                                        "path" to "file2.txt"
                                        "size" to "10"
                                        "type" to "file"
                                    },
                                )
                            "attributes" to
                                jsonArray(
                                    jsonObj {
                                        "name" to "Publication date"
                                        "value" to "2019"
                                    },
                                )
                        },
                    )
            }
    }

val invalidFileSubmissionBody =
    jsonObj {
        "accno" to "S-EPMC8901234"
        "attributes" to
            jsonArray({
                "name" to "ReleaseDate"
                "value" to OffsetDateTime.now().toStringDate()
            })
        "section" to
            jsonObj {
                "type" to "Study"
                "files" to
                    jsonArray(
                        jsonObj {
                            "path" to "file3.txt"
                            "size" to "10"
                            "type" to "file"
                        },
                    )
                "subsections" to
                    jsonArray(
                        jsonObj {
                            "type" to "Publication"
                            "attributes" to
                                jsonArray(
                                    jsonObj {
                                        "name" to "Publication date"
                                        "value" to "2019"
                                    },
                                )
                        },
                    )
            }
    }

val processedSubmissionBody =
    jsonObj {
        "accno" to "S-EPMC1234567"
        "attributes" to
            jsonArray({
                "name" to "ReleaseDate"
                "value" to OffsetDateTime.now().toStringDate()
            })
        "section" to
            jsonObj {
                "type" to "Study"
                "files" to
                    jsonArray(
                        jsonObj {
                            "path" to "file1.txt"
                            "size" to "10"
                            "type" to "file"
                        },
                    )
                "subsections" to
                    jsonArray(
                        jsonObj {
                            "type" to "Publication"
                            "attributes" to
                                jsonArray(
                                    jsonObj {
                                        "name" to "Publication date"
                                        "value" to "2019"
                                    },
                                )
                        },
                    )
            }
    }

internal val docSubmission =
    SubmissionDocument(
        accNo = "S-123SUCCESS",
        body = submissionBody.toString(),
        status = SubmissionStatus.LOADED,
        sourceFile = "sourceFile1",
        posInFile = 0,
        sourceTime = 2021_03_14_1,
        files = listOf(),
        updated = Instant.parse("2021-03-14T08:41:45.090Z"),
    )

internal val invalidFileSubmission =
    SubmissionDocument(
        accNo = "S-EPMC8901234",
        body = invalidFileSubmissionBody.toString(),
        status = SubmissionStatus.LOADED,
        sourceFile = "sourceFile2",
        posInFile = 1,
        sourceTime = 2021_03_14_2,
        files = listOf(),
        updated = Instant.parse("2021-03-14T08:41:45.090Z"),
    )

internal val processedSubmission =
    SubmissionDocument(
        accNo = "S-EPMC1234567",
        body = processedSubmissionBody.toString(),
        status = SubmissionStatus.PROCESSED,
        sourceFile = "sourceFile1",
        posInFile = 0,
        sourceTime = 2021_03_14_2,
        files = listOf(),
        updated = Instant.parse("2021-03-14T08:41:45.090Z"),
    )
