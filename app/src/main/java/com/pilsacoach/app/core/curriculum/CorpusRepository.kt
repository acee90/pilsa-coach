package com.pilsacoach.app.core.curriculum

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CorpusRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var cached: CorpusData? = null

    suspend fun getCorpus(): CorpusData = withContext(Dispatchers.IO) {
        cached?.let { return@withContext it }

        val charsRaw = context.assets.open("corpus/chars_by_structure.json")
            .bufferedReader().use { it.readText() }
        val wordsRaw = context.assets.open("corpus/words.json")
            .bufferedReader().use { it.readText() }
        val sentencesRaw = context.assets.open("corpus/sentences.json")
            .bufferedReader().use { it.readText() }

        val data = CorpusData(
            charsByStructure = json.decodeFromString<Map<String, List<String>>>(charsRaw),
            words = json.decodeFromString<List<WordCorpusEntry>>(wordsRaw),
            sentences = json.decodeFromString<List<SentenceCorpusEntry>>(sentencesRaw),
        )
        cached = data
        data
    }
}
