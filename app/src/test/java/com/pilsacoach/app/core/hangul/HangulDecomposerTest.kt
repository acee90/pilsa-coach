package com.pilsacoach.app.core.hangul

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HangulDecomposerTest {

    @Test
    fun decomposesSixRepresentativeCharactersAccurately() {
        val cases = listOf(
            Triple('가', HangulStructureType.S1_V_NO, listOf("STRUCT:S1_V_NO", "CHO:ㄱ", "JUNG:ㅏ")),
            Triple('고', HangulStructureType.S2_H_NO, listOf("STRUCT:S2_H_NO", "CHO:ㄱ", "JUNG:ㅗ")),
            Triple('과', HangulStructureType.S3_C_NO, listOf("STRUCT:S3_C_NO", "CHO:ㄱ", "JUNG:ㅘ")),
            Triple('달', HangulStructureType.S4_V_YES, listOf("STRUCT:S4_V_YES", "CHO:ㄷ", "JUNG:ㅏ", "JONG:ㄹ")),
            Triple('능', HangulStructureType.S5_H_YES, listOf("STRUCT:S5_H_YES", "CHO:ㄴ", "JUNG:ㅡ", "JONG:ㅇ")),
            Triple('관', HangulStructureType.S6_C_YES, listOf("STRUCT:S6_C_YES", "CHO:ㄱ", "JUNG:ㅘ", "JONG:ㄴ")),
        )

        for ((ch, expectedStruct, expectedKeys) in cases) {
            val result = HangulDecomposer.decompose(ch)
            assertNotNull("Expected Hangul syllable for $ch", result)
            assertEquals("Structure mismatch for $ch", expectedStruct, result?.structureType)
            assertEquals("Stat keys mismatch for $ch", expectedKeys, result?.statKeys())
        }
    }

    @Test
    fun handlesUnicodeBoundariesAndCompoundJongseong() {
        val first = HangulDecomposer.decompose('가')
        assertEquals(0, first?.choIndex)
        assertEquals(0, first?.jungIndex)
        assertEquals(0, first?.jongIndex)
        assertNull(first?.jongChar)

        val last = HangulDecomposer.decompose('힣')
        assertEquals(18, last?.choIndex)
        assertEquals(20, last?.jungIndex)
        assertEquals(27, last?.jongIndex)
        assertEquals('ㅎ', last?.jongChar)
        assertEquals(HangulStructureType.S4_V_YES, last?.structureType)

        val compound = HangulDecomposer.decompose('밝')
        assertEquals('ㅂ', compound?.choChar)
        assertEquals('ㅏ', compound?.jungChar)
        assertEquals('ㄺ', compound?.jongChar)
        assertEquals(HangulStructureType.S4_V_YES, compound?.structureType)
    }

    @Test
    fun returnsNullForNonHangulCharacters() {
        assertNull(HangulDecomposer.decompose('A'))
        assertNull(HangulDecomposer.decompose('1'))
        assertNull(HangulDecomposer.decompose(' '))
        assertNull(HangulDecomposer.decompose('ㄱ'))
        assertNull(HangulDecomposer.decompose('ㅏ'))
        assertNull(HangulDecomposer.decompose('.'))
    }

    @Test
    fun sampleCharsMatchTheirDeclaredStructure() {
        for (structure in HangulStructureType.entries) {
            assertTrue(structure.sampleChars.isNotEmpty())
            for (ch in structure.sampleChars) {
                val decomposed = HangulDecomposer.decompose(ch)
                assertNotNull("Expected valid syllable for $ch in $structure", decomposed)
                assertEquals("Char $ch in $structure misclassified", structure, decomposed?.structureType)
            }
        }
    }
}
