package com.pilsacoach.app.core.font

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import com.pilsacoach.app.core.database.entities.FontProfileEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

data class ResolvedGlyphFont(
    val typeface: Typeface,
    val effectiveFontId: String,
    val isFallback: Boolean,
)

/**
 * 폰트 Typeface 캐싱 및 Paint.hasGlyph() 미지원 글리프의 마루 부리 Regular 자동 폴백 처리기.
 */
@Singleton
class FallbackTypefaceResolver @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val typefaceCache = ConcurrentHashMap<String, Typeface>()
    private val fallbackProfile = BundledFonts.seedEntities()
        .first { it.id == BundledFonts.FALLBACK_FONT_ID }

    fun resolveForFont(profile: FontProfileEntity): Typeface {
        typefaceCache[profile.id]?.let { return it }
        val loaded = loadTypeface(profile) ?: loadFallbackTypeface()
        typefaceCache[profile.id] = loaded
        return loaded
    }

    fun resolveForGlyph(profile: FontProfileEntity, targetChar: Char): ResolvedGlyphFont {
        val primary = resolveForFont(profile)
        val paint = Paint().apply { typeface = primary }
        if (profile.id == BundledFonts.FALLBACK_FONT_ID || paint.hasGlyph(targetChar.toString())) {
            return ResolvedGlyphFont(
                typeface = primary,
                effectiveFontId = profile.id,
                isFallback = false,
            )
        }
        return ResolvedGlyphFont(
            typeface = loadFallbackTypeface(),
            effectiveFontId = BundledFonts.FALLBACK_FONT_ID,
            isFallback = true,
        )
    }

    fun evict(fontId: String) {
        typefaceCache.remove(fontId)
    }

    private fun loadFallbackTypeface(): Typeface {
        return typefaceCache.getOrPut(BundledFonts.FALLBACK_FONT_ID) {
            loadTypeface(fallbackProfile) ?: Typeface.DEFAULT
        }
    }

    private fun loadTypeface(profile: FontProfileEntity): Typeface? {
        return runCatching {
            if (profile.isUserImported) {
                val file = File(profile.storagePath)
                if (file.exists()) Typeface.createFromFile(file) else null
            } else {
                Typeface.createFromAsset(context.assets, profile.storagePath)
            }
        }.getOrNull()
    }
}
