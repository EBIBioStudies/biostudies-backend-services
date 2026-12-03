package uk.ac.ebi.biostd.files.utils

import org.springframework.web.multipart.MultipartFile
import uk.ac.ebi.biostd.io.FileUtils
import uk.ac.ebi.biostd.io.Permissions
import uk.ac.ebi.biostd.io.RWXRWX___
import uk.ac.ebi.biostd.io.RW_RW____
import java.nio.file.Path

internal fun transferTo(
    target: Path,
    file: MultipartFile,
) {
    FileUtils.copyOrReplaceFile(
        source = file,
        target = target.toFile(),
        permissions = Permissions(RW_RW____, RWXRWX___),
    )
}
