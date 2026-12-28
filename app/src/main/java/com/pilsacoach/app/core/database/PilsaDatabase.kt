package com.pilsacoach.app.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.pilsacoach.app.core.database.dao.FontProfileDao
import com.pilsacoach.app.core.database.entities.FontProfileEntity

/**
 * 필사코치 로컬 Room 데이터베이스.
 * Phase 1에서는 font_profiles만 포함하며, Phase 2/3에서 세션·시도·통계·스트릭·커스텀 문장 테이블을 확장한다.
 */
@Database(
    entities = [FontProfileEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class PilsaDatabase : RoomDatabase() {
    abstract fun fontProfileDao(): FontProfileDao
}
