package com.pilsacoach.app.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.pilsacoach.app.core.database.dao.CharacterAttemptDao
import com.pilsacoach.app.core.database.dao.CustomTextDao
import com.pilsacoach.app.core.database.dao.DailyStreakDao
import com.pilsacoach.app.core.database.dao.FontProfileDao
import com.pilsacoach.app.core.database.dao.HangulStatDao
import com.pilsacoach.app.core.database.dao.PracticeSessionDao
import com.pilsacoach.app.core.database.entities.CharacterAttemptEntity
import com.pilsacoach.app.core.database.entities.CustomTextEntity
import com.pilsacoach.app.core.database.entities.DailyStreakEntity
import com.pilsacoach.app.core.database.entities.FontProfileEntity
import com.pilsacoach.app.core.database.entities.HangulStatEntity
import com.pilsacoach.app.core.database.entities.PracticeSessionEntity

/**
 * 필사코치 로컬 Room 데이터베이스 (v3).
 * Phase 2에서 세션·시도·한글 통계·스트릭·커스텀 문장 테이블을 추가했고,
 * v3에서 고쳐 쓰기(재도전)와 원본 획 연결용 `source_attempt_id` 컬럼을 추가한다.
 */
@Database(
    entities = [
        FontProfileEntity::class,
        PracticeSessionEntity::class,
        CharacterAttemptEntity::class,
        HangulStatEntity::class,
        DailyStreakEntity::class,
        CustomTextEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
abstract class PilsaDatabase : RoomDatabase() {
    abstract fun fontProfileDao(): FontProfileDao
    abstract fun practiceSessionDao(): PracticeSessionDao
    abstract fun characterAttemptDao(): CharacterAttemptDao
    abstract fun hangulStatDao(): HangulStatDao
    abstract fun dailyStreakDao(): DailyStreakDao
    abstract fun customTextDao(): CustomTextDao

    companion object {
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `practice_sessions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `session_type` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `target_minutes` INTEGER NOT NULL,
                        `current_card_index` INTEGER NOT NULL,
                        `total_cards` INTEGER NOT NULL,
                        `plan_json` TEXT NOT NULL,
                        `font_id` TEXT NOT NULL,
                        `custom_text_id` INTEGER,
                        `started_at` INTEGER NOT NULL,
                        `completed_at` INTEGER,
                        `elapsed_millis` INTEGER NOT NULL,
                        `average_score` REAL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_practice_sessions_status_started_at` ON `practice_sessions` (`status`, `started_at`)",
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `character_attempts` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `session_id` INTEGER NOT NULL,
                        `card_index` INTEGER NOT NULL,
                        `slot_index` INTEGER NOT NULL,
                        `target_char` TEXT NOT NULL,
                        `cell_stage` TEXT NOT NULL,
                        `is_baseline` INTEGER NOT NULL,
                        `cho_index` INTEGER NOT NULL,
                        `jung_index` INTEGER NOT NULL,
                        `jong_index` INTEGER NOT NULL,
                        `structure_type` TEXT NOT NULL,
                        `strokes_blob` BLOB NOT NULL,
                        `brush_size_ratio` REAL NOT NULL,
                        `score_total` REAL NOT NULL,
                        `score_alignment` REAL NOT NULL,
                        `score_size` REAL NOT NULL,
                        `score_similarity` REAL NOT NULL,
                        `score_zone_balance` REAL NOT NULL,
                        `score_tilt` REAL NOT NULL,
                        `ink_length_ratio` REAL NOT NULL,
                        `weak_metric` TEXT,
                        `tip_code` TEXT,
                        `created_at` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_character_attempts_session_id` ON `character_attempts` (`session_id`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_character_attempts_target_char_is_baseline` ON `character_attempts` (`target_char`, `is_baseline`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_character_attempts_structure_type` ON `character_attempts` (`structure_type`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_character_attempts_created_at` ON `character_attempts` (`created_at`)",
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `hangul_stats` (
                        `key` TEXT NOT NULL,
                        `attempt_count` INTEGER NOT NULL,
                        `ema_score` REAL NOT NULL,
                        `last_updated_at` INTEGER NOT NULL,
                        PRIMARY KEY(`key`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_hangul_stats_attempt_count_ema_score` ON `hangul_stats` (`attempt_count`, `ema_score`)",
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `daily_streaks` (
                        `date_epoch_day` INTEGER NOT NULL,
                        `completed_minutes` INTEGER NOT NULL,
                        `actual_elapsed_millis` INTEGER NOT NULL,
                        `completed_chars` INTEGER NOT NULL,
                        `goal_met` INTEGER NOT NULL,
                        PRIMARY KEY(`date_epoch_day`)
                    )
                    """.trimIndent(),
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `custom_texts` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `last_practiced_at` INTEGER,
                        `created_at` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_custom_texts_last_practiced_at` ON `custom_texts` (`last_practiced_at`)",
                )
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `character_attempts` ADD COLUMN `source_attempt_id` INTEGER")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_character_attempts_source_attempt_id` ON `character_attempts` (`source_attempt_id`)",
                )
            }
        }
    }
}
