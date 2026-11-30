package uk.ac.ebi.biostd.io.builder

import uk.ac.ebi.biostd.extended.model.ExtAttribute
import uk.ac.ebi.biostd.extended.model.ExtFileType
import uk.ac.ebi.biostd.extended.model.NOT_CALCULATED_MD5
import uk.ac.ebi.biostd.extended.model.NfsFile
import uk.ac.ebi.biostd.io.ext.size
import java.io.File

internal fun createFile(
    path: String,
    file: File,
    size: Long,
    type: ExtFileType,
    attributes: List<ExtAttribute>,
): NfsFile =
    NfsFile(
        filePath = path,
        relPath = "Files/$path",
        file = file,
        fullPath = file.absolutePath,
        md5 = NOT_CALCULATED_MD5,
        size = size,
        type = type,
        attributes = attributes,
    )

internal fun createFile(
    path: String,
    file: File,
    attributes: List<ExtAttribute>,
): NfsFile =
    NfsFile(
        filePath = path,
        relPath = "Files/$path",
        file = file,
        fullPath = file.absolutePath,
        md5 = NOT_CALCULATED_MD5,
        size = file.size(),
        attributes = attributes,
    )
