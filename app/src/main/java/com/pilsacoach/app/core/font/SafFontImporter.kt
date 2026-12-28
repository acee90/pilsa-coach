package com.pilsacoach.app.core.font

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import com.pilsacoach.app.core.database.entities.FontProfileEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

sealed interface FontImportResult {
    data class Success(val profile: FontProfileEntity) : FontImportResult
    data class Failure(val message: String) : FontImportResult
}

/**
 * Android SAF URI에서 개인 TTF/OTF 폰트를 앱 내부 저장소(filesDir/user_fonts/)로 복사하고 검증한다.
 */
@Singleton
class SafFontImporter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val fontRepository: FontRepository,
) {
    suspend fun importFont(uri: Uri): FontImportResult = withContext(Dispatchers.IO) {
        val rawName = resolveDisplayName(uri) ?: "custom_font.ttf"
        val extension = rawName.substringAfterLast('.', missingDelimiterValue = "").lowercase()
        if (extension !in ALLOWED_EXTENSIONS) {
            return@withContext FontImportResult.Failure("TTF 또는 OTF 폰트 파일만 불러올 수 있어요.")
        }

        val fontsDir = File(context.filesDir, USER_FONTS_DIR).apply { mkdirs() }
        val uuid = UUID.randomUUID().toString()
        val destFile = File(fontsDir, "$uuid.$extension")

        try {
            val input = context.contentResolver.openInputStream(uri)
                ?: return@withContext FontImportResult.Failure("선택한 파일을 열 수 없어요.")

            var totalBytes = 0L
            input.use { stream ->
                destFile.outputStream().use { out ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = stream.read(buffer)
                        if (read < 0) break
                        totalBytes += read
                        if (totalBytes > MAX_FONT_BYTES) {
                            throw IllegalStateException("파일 크기는 30MB 이하만 지원해요.")
                        }
                        out.write(buffer, 0, read)
                    }
                }
            }

            if (totalBytes < MIN_FONT_BYTES) {
                destFile.delete()
                return@withContext FontImportResult.Failure("유효하지 않은 폰트 파일이에요.")
            }

            val typeface = try {
                Typeface.createFromFile(destFile)
            } catch (_: Exception) {
                destFile.delete()
                return@withContext FontImportResult.Failure("폰트 형식을 읽지 못했어요. 다른 TTF/OTF 파일을 선택해 주세요.")
            }

            val paint = Paint().apply { this.typeface = typeface }
            if (!paint.hasGlyph("가")) {
                destFile.delete()
                return@withContext FontImportResult.Failure("한글 글리프('가')가 포함되지 않은 폰트예요.")
            }

            val displayName = rawName.substringBeforeLast('.').ifBlank { "사용자 폰트" }.take(32)
            val entity = FontProfileEntity(
                id = "user_$uuid",
                displayName = displayName,
                storagePath = destFile.absolutePath,
                licenseNote = "사용자 로컬 불러오기 (비공개)",
                isUserImported = true,
                isSelected = true,
                createdAt = System.currentTimeMillis(),
            )
            fontRepository.saveImportedFont(entity, selectImmediately = true)
            FontImportResult.Success(entity)
        } catch (e: IllegalStateException) {
            destFile.delete()
            FontImportResult.Failure(e.message ?: "폰트 불러오기에 실패했어요.")
        } catch (_: Exception) {
            destFile.delete()
            FontImportResult.Failure("폰트 파일을 복사하는 중 오류가 발생했어요.")
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    companion object {
        private const val USER_FONTS_DIR = "user_fonts"
        private const val MIN_FONT_BYTES = 1024L
        private const val MAX_FONT_BYTES = 30L * 1024L * 1024L
        private val ALLOWED_EXTENSIONS = setOf("ttf", "otf")
    }
}
