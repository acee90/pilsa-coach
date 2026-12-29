package com.pilsacoach.app.core.curriculum

import com.pilsacoach.app.core.hangul.HangulDecomposer
import com.pilsacoach.app.core.hangul.HangulStructureType
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CorpusIntegrityTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun resolveCorpusFile(filename: String): File {
        val candidates = listOf(
            File("src/main/assets/corpus/$filename"),
            File("app/src/main/assets/corpus/$filename"),
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Corpus asset not found: $filename (cwd=${File(".").absolutePath})")
    }

    @Test
    fun charsByStructureMatchesUnicodeDecomposition() {
        val raw = resolveCorpusFile("chars_by_structure.json").readText()
        val data = json.decodeFromString<Map<String, List<String>>>(raw)

        assertEquals(HangulStructureType.entries.size, data.size)
        for (struct in HangulStructureType.entries) {
            val chars = data[struct.name]
            assertNotNull("Missing structure key: ${struct.name}", chars)
            assertTrue("Structure ${struct.name} should have >= 20 chars", chars!!.size >= 20)
            assertEquals("Duplicate chars found in ${struct.name}", chars.size, chars.toSet().size)
            for (token in chars) {
                assertEquals("Expected single char in ${struct.name}, got '$token'", 1, token.length)
                val decomposed = HangulDecomposer.decompose(token[0])
                assertNotNull("Non-Hangul char '$token' in ${struct.name}", decomposed)
                assertEquals(
                    "Char '$token' misclassified under ${struct.name}",
                    struct,
                    decomposed!!.structureType,
                )
            }
        }
    }

    @Test
    fun wordsCorpusHasValidStructuresAndMinimumCount() {
        val raw = resolveCorpusFile("words.json").readText()
        val words = json.decodeFromString<List<WordCorpusEntry>>(raw)
        assertTrue("Expected >= 50 words, got ${words.size}", words.size >= 50)
        assertEquals("Duplicate words found", words.size, words.map { it.word }.toSet().size)

        val validStructNames = HangulStructureType.entries.map { it.name }.toSet()
        for (entry in words) {
            assertTrue("Blank word entry", entry.word.isNotBlank())
            assertTrue("Word '${entry.word}' has no structures", entry.structures.isNotEmpty())
            val actualStructs = entry.word.mapNotNull { HangulDecomposer.decompose(it)?.structureType?.name }.toSet()
            for (st in entry.structures) {
                assertTrue("Invalid structure '$st' in '${entry.word}'", st in validStructNames)
                assertTrue("Word '${entry.word}' claims '$st' but actual=$actualStructs", st in actualStructs)
            }
        }
    }

    @Test
    fun sentencesCorpusHasExpectedSizeAndNonBlankEntries() {
        val raw = resolveCorpusFile("sentences.json").readText()
        val sentences = json.decodeFromString<List<SentenceCorpusEntry>>(raw)
        assertTrue(
            "Expected 60..100 sentences, got ${sentences.size}",
            sentences.size in 60..100,
        )
        assertEquals("Duplicate sentence IDs", sentences.size, sentences.map { it.id }.toSet().size)
        for (entry in sentences) {
            assertTrue("Blank sentence text for id=${entry.id}", entry.text.isNotBlank())
            assertTrue("Blank sentence source for id=${entry.id}", entry.source.isNotBlank())
        }
    }
}
