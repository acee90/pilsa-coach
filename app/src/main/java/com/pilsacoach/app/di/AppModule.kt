package com.pilsacoach.app.di

import android.content.Context
import androidx.room.Room
import com.pilsacoach.app.core.database.PilsaDatabase
import com.pilsacoach.app.core.database.dao.FontProfileDao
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
        ).build()
    }

    @Provides
    fun provideFontProfileDao(db: PilsaDatabase): FontProfileDao = db.fontProfileDao()
}
