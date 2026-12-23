package uk.ac.ebi.biostd.tsv.deserialization.chunks

import com.google.common.collect.Lists
import org.apache.commons.csv.CSVFormat
import org.apache.commons.csv.CSVRecord
import uk.ac.ebi.biostd.base.like
import uk.ac.ebi.biostd.base.nullIfBlank
import uk.ac.ebi.biostd.base.scape
import uk.ac.ebi.biostd.model.constants.FileFields
import uk.ac.ebi.biostd.model.constants.LinkFields
import uk.ac.ebi.biostd.model.constants.SectionFields
import uk.ac.ebi.biostd.model.constants.TABLE_REGEX
import uk.ac.ebi.biostd.tsv.TAB
import uk.ac.ebi.biostd.tsv.TSV_COMMENT
import uk.ac.ebi.biostd.tsv.deserialization.model.FileChunk
import uk.ac.ebi.biostd.tsv.deserialization.model.FileTableChunk
import uk.ac.ebi.biostd.tsv.deserialization.model.LinkChunk
import uk.ac.ebi.biostd.tsv.deserialization.model.LinksTableChunk
import uk.ac.ebi.biostd.tsv.deserialization.model.RootSectionTableChunk
import uk.ac.ebi.biostd.tsv.deserialization.model.RootSubSectionChunk
import uk.ac.ebi.biostd.tsv.deserialization.model.SubSectionChunk
import uk.ac.ebi.biostd.tsv.deserialization.model.SubSectionTableChunk
import uk.ac.ebi.biostd.tsv.deserialization.model.TsvChunk
import uk.ac.ebi.biostd.tsv.deserialization.model.TsvChunkLine
import uk.ac.ebi.biostd.util.collections.findThird
import uk.ac.ebi.biostd.util.collections.split
import uk.ac.ebi.biostd.util.regex.findGroup
import java.io.StringReader
import java.util.Queue

/** Parses PageTab blocks without validating required submission attributes. */
class TsvChunkGenerator {
    private val parser: CSVFormat = createParser()

    fun chunks(pageTab: String): Queue<TsvChunk> =
        chunkLines(pageTab)
            .split { it.isEmpty() }
            .mapTo(Lists.newLinkedList()) { createChunk(it) }

    private fun createChunk(lines: List<TsvChunkLine>): TsvChunk {
        val header = lines.first()
        val type = header.first()

        return when {
            type == null -> error("PageTab blocks type is required")
            type like LinkFields.LINK -> LinkChunk(lines)
            type like FileFields.FILE -> FileChunk(lines)
            type like SectionFields.LINKS -> LinksTableChunk(lines)
            type like SectionFields.FILES -> FileTableChunk(lines)
            type.matches(TABLE_REGEX) ->
                when (val group = TABLE_REGEX.findGroup(type, 1)) {
                    null -> RootSectionTableChunk(lines)
                    else -> SubSectionTableChunk(lines, group)
                }

            else -> header.findThird()?.let { SubSectionChunk(lines, it) } ?: RootSubSectionChunk(lines)
        }
    }

    private fun chunkLines(pageTab: String): List<TsvChunkLine> {
        /**
         * Change scape character in records values (values defined tab limited). If value is an empty String is
         * replaced with null.
         */
        fun processRecord(record: String): String? =
            record
                .replace(ESCAPED_QUOTE, SIMPLE_QUOTE)
                .nullIfBlank()

        val parsedChunks = parser.parse(StringReader(escapeQuotes(pageTab)))
        return parsedChunks.mapIndexedNotNull { idx, csvRecord ->
            val record = csvRecord.asList()
            val firstValue = record.firstOrNull { it.isNotBlank() }
            when {
                firstValue == null -> TsvChunkLine(idx, emptyList())
                record.first().isBlank() && firstValue.startsWith(TSV_COMMENT) -> null
                else -> TsvChunkLine(idx, record.map { processRecord(it) })
            }
        }
    }

    private fun escapeQuotes(pageTab: String): String =
        SIMPLE_QUOTE_REGEX
            .findAll(pageTab)
            .fold(pageTab) { result, match -> result.replace(match.value, match.value.scape(QUOTE)) }

    private fun CSVRecord.asList(): List<String> = map { it }

    companion object {
        private val SIMPLE_QUOTE_REGEX = "(\")([^\n|\t|\"]*)(\")".toRegex()
        private const val QUOTE = "\""
        private const val ESCAPED_QUOTE = "\\\""
        private const val SIMPLE_QUOTE = "\""

        private fun createParser(): CSVFormat =
            CSVFormat.DEFAULT
                .withDelimiter(TAB)
                .withQuote('"')
                .withIgnoreSurroundingSpaces()
                .withIgnoreEmptyLines(false)
                .withCommentMarker(TSV_COMMENT)
    }
}
