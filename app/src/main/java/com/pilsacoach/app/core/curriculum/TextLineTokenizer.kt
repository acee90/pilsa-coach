package com.pilsacoach.app.core.curriculum

import com.pilsacoach.app.core.hangul.HangulDecomposer

/**
 * 문장 · 사용자 직접 입력 텍스트를 세로 8~10칸 고정 그리드에 맞게 줄바꿈 및 카드 분할하는 토크나이저.
 */
object TextLineTokenizer {

    const val MIN_COLS = 8
    const val MAX_COLS = 10
    const val DEFAULT_COLS = 9
    private val PUNCTUATION = setOf(',', '.', '!', '?', '·', ';', ':')

    fun isScorableChar(ch: Char): Boolean = HangulDecomposer.isHangulSyllable(ch)

    fun wrapLines(rawText: String, maxCols: Int = DEFAULT_COLS): List<String> {
        val cols = maxCols.coerceIn(MIN_COLS, MAX_COLS)
        val paragraphs = rawText
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .split('\n')
            .map { it.trim().replace(Regex("\\s+"), " ") }
            .filter { it.isNotEmpty() }

        if (paragraphs.isEmpty()) return emptyList()

        val allLines = ArrayList<String>()
        for (paragraph in paragraphs) {
            val tokens = paragraph.split(" ")
            val current = StringBuilder()

            for (rawToken in tokens) {
                if (rawToken.isEmpty()) continue
                // 구두점 단독 토큰은 직전 줄 끝에 부착해 다음 줄 첫 칸 고아 구두점을 방지
                if (rawToken.all { it in PUNCTUATION } && current.isNotEmpty()) {
                    current.append(rawToken)
                    continue
                }

                if (rawToken.length > cols) {
                    if (current.isNotEmpty()) {
                        allLines.add(current.toString())
                        current.clear()
                    }
                    val chunks = rawToken.chunked(cols)
                    chunks.forEachIndexed { idx, chunk ->
                        if (idx == chunks.lastIndex && chunk.all { it in PUNCTUATION } && allLines.isNotEmpty()) {
                            allLines[allLines.lastIndex] = allLines.last() + chunk
                        } else {
                            allLines.add(chunk)
                        }
                    }
                    continue
                }

                if (current.isEmpty()) {
                    current.append(rawToken)
                } else if (current.length + 1 + rawToken.length <= cols) {
                    current.append(' ').append(rawToken)
                } else {
                    allLines.add(current.toString())
                    current.clear()
                    current.append(rawToken)
                }
            }

            if (current.isNotEmpty()) {
                allLines.add(current.toString())
            }
        }

        // 후처리: 다음 줄 맨 앞이 단독 구두점으로 시작하는 경우 직전 줄 끝으로 이동
        var i = 1
        while (i < allLines.size) {
            val line = allLines[i]
            val first = line.firstOrNull()
            if (first != null && first in PUNCTUATION) {
                val punctPrefix = line.takeWhile { it in PUNCTUATION }
                val remainder = line.drop(punctPrefix.length).trimStart()
                allLines[i - 1] = allLines[i - 1] + punctPrefix
                if (remainder.isEmpty()) {
                    allLines.removeAt(i)
                    continue
                } else {
                    allLines[i] = remainder
                }
            }
            i++
        }

        return allLines
    }

    fun splitIntoSentenceCards(
        rawText: String,
        source: String = "",
        maxCols: Int = DEFAULT_COLS,
        maxRowsPerCard: Int = 3,
    ): List<SessionCard.SentenceCard> {
        val safeRows = maxRowsPerCard.coerceAtLeast(1)
        val lines = wrapLines(rawText, maxCols)
        if (lines.isEmpty()) return emptyList()
        return lines.chunked(safeRows).map { group ->
            SessionCard.SentenceCard(
                text = group.joinToString(" "),
                source = source,
            )
        }
    }
}
