package com.pilsacoach.app.di

import android.content.Context
import androidx.room.Room
import com.pilsacoach.app.core.database.PilsaDatabase
import com.pilsacoach.app.core.database.dao.CharacterAttemptDao
import com.pilsacoach.app.core.database.dao.CustomTextDao
import com.pilsacoach.app.core.database.dao.DailyStreakDao
import com.pilsacoach.app.core.database.dao.FontProfileDao
import com.pilsacoach.app.core.database.dao.HangulStatDao
import com.pilsacoach.app.core.database.dao.PracticeSessionDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun providePilsaDatabase(
        @ApplicationContext context: Context,
    ): PilsaDatabase {
        return Room.databaseBuilder(
            context,
            PilsaDatabase::class.java,
            "pilsa_coach.db",
        )
            .addMigrations(PilsaDatabase.MIGRATION_1_2, PilsaDatabase.MIGRATION_2_3)
            .build()
    }

    @Provides
    fun provideFontProfileDao(db: PilsaDatabase): FontProfileDao = db.fontProfileDao()

    @Provides
    fun providePracticeSessionDao(db: PilsaDatabase): PracticeSessionDao = db.practiceSessionDao()

    @Provides
    fun provideCharacterAttemptDao(db: PilsaDatabase): CharacterAttemptDao = db.characterAttemptDao()

    @Provides
    fun provideHangulStatDao(db: PilsaDatabase): HangulStatDao = db.hangulStatDao()

    @Provides
    fun provideDailyStreakDao(db: PilsaDatabase): DailyStreakDao = db.dailyStreakDao()

    @Provides
    fun provideCustomTextDao(db: PilsaDatabase): CustomTextDao = db.customTextDao()
}
