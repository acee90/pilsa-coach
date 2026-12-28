package com.pilsacoach.app.core.skeleton

import android.content.Context
import android.util.LruCache
import com.pilsacoach.app.core.database.entities.FontProfileEntity
import com.pilsacoach.app.core.font.FallbackTypefaceResolver
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class ResolvedGlyphGuide(
    val guide: GlyphGuideData,
    val isFallbackFont: Boolean,
)

/**
 * 실시간 스켈레톤 + Distance Transform 2계층 캐시 저장소.
 * - L1: 메모리 LruCache (최대 200글자)
 * - L2: cacheDir/skeletons/{effectiveFontId}/{codePoint}.bin
 */
@Singleton
class GlyphGuideRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val typefaceResolver: FallbackTypefaceResolver,
) {
    private val memoryCache = LruCache<String, GlyphGuideData>(MEMORY_CACHE_CAPACITY)
    private val cacheRoot = File(context.cacheDir, "skeletons")

    suspend fun getGuide(
        fontProfile: FontProfileEntity,
        targetChar: Char,
    ): ResolvedGlyphGuide = withContext(Dispatchers.Default) {
        val resolvedFont = typefaceResolver.resolveForGlyph(fontProfile, targetChar)
        val cacheKey = "${resolvedFont.effectiveFontId}:${targetChar.code}"

        memoryCache.get(cacheKey)?.let { cached ->
            return@withContext ResolvedGlyphGuide(cached, resolvedFont.isFallback)
        }

        val diskFile = File(cacheRoot, "${resolvedFont.effectiveFontId}/${targetChar.code}.bin")
        if (diskFile.exists()) {
            val decoded = runCatching { GlyphGuideDiskCodec.decode(diskFile.readBytes()) }.getOrNull()
            if (decoded != null) {
                memoryCache.put(cacheKey, decoded)
                return@withContext ResolvedGlyphGuide(decoded, resolvedFont.isFallback)
            }
        }

        val binary = AndroidGlyphRasterizer.rasterize(targetChar, resolvedFont.typeface)
        val thinned = ZhangSuenThinning.thin(binary)
        val pruned = SpurPruner.prune(thinned, SpurPruner.DEFAULT_MIN_SPUR_LENGTH)
        val extracted = PolylineExtractor.extract(pruned, PolylineExtractor.DEFAULT_RDP_EPSILON)
        val dtField = DistanceTransform.compute(pruned, DistanceTransform.DEFAULT_DT_SIZE)

        val data = GlyphGuideData(
            fontId = resolvedFont.effectiveFontId,
            charCode = targetChar.code,
            polylines = extracted.polylines,
            totalRefLength = extracted.totalRefLength,
            centroidX = extracted.centroidX,
            centroidY = extracted.centroidY,
            boundsLeft = extracted.boundsLeft,
            boundsTop = extracted.boundsTop,
            boundsRight = extracted.boundsRight,
            boundsBottom = extracted.boundsBottom,
            dtSize = DistanceTransform.DEFAULT_DT_SIZE,
            distanceField = dtField,
        )

        memoryCache.put(cacheKey, data)
        runCatching {
            diskFile.parentFile?.mkdirs()
            diskFile.writeBytes(GlyphGuideDiskCodec.encode(data))
        }

        ResolvedGlyphGuide(data, resolvedFont.isFallback)
    }

    suspend fun prefetch(fontProfile: FontProfileEntity, chars: Iterable<Char>) {
        val unique = chars.filter { !it.isWhitespace() }.distinct()
        for (ch in unique) {
            getGuide(fontProfile, ch)
        }
    }

    companion object {
        private const val MEMORY_CACHE_CAPACITY = 200
    }
}
