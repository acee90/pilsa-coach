package com.pilsacoach.app.core.font

import com.pilsacoach.app.core.database.dao.FontProfileDao
import com.pilsacoach.app.core.database.entities.FontProfileEntity
import kotlinx.coroutines.flow.Flow
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FontRepository @Inject constructor(
    private val dao: FontProfileDao,
    private val typefaceResolver: FallbackTypefaceResolver,
) {
    val fonts: Flow<List<FontProfileEntity>> = dao.observeAll()

    suspend fun ensureSeeded() {
        dao.insertIgnoreAll(BundledFonts.seedEntities())
        if (dao.getSelected() == null) {
            dao.selectFont(BundledFonts.DEFAULT_FONT_ID)
        }
    }

    suspend fun selectFont(fontId: String) {
        dao.selectFont(fontId)
    }

    suspend fun getSelectedFont(): FontProfileEntity {
        ensureSeeded()
        return dao.getSelected()
            ?: dao.getById(BundledFonts.DEFAULT_FONT_ID)
            ?: BundledFonts.seedEntities().first()
    }

    suspend fun getById(fontId: String): FontProfileEntity? = dao.getById(fontId)

    suspend fun saveImportedFont(entity: FontProfileEntity, selectImmediately: Boolean = true) {
        dao.upsert(entity)
        if (selectImmediately) {
            dao.selectFont(entity.id)
        }
    }

    suspend fun deleteUserFont(fontId: String): Boolean {
        val target = dao.getById(fontId) ?: return false
        if (!target.isUserImported) return false
        val wasSelected = target.isSelected
        val deletedRows = dao.deleteUserFont(fontId)
        if (deletedRows > 0) {
            runCatching { File(target.storagePath).delete() }
            typefaceResolver.evict(fontId)
            if (wasSelected) {
                dao.selectFont(BundledFonts.DEFAULT_FONT_ID)
            }
            return true
        }
        return false
    }
}
