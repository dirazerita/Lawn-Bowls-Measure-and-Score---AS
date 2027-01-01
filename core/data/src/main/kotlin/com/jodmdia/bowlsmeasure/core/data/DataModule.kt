package com.jodmdia.bowlsmeasure.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import com.jodmdia.bowlsmeasure.core.data.db.BowlsDatabase
import com.jodmdia.bowlsmeasure.core.data.db.MatchDao
import com.jodmdia.bowlsmeasure.core.data.db.PlayerDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

fun interface Clock {
    fun now(): Long
}

/** For disk, decoding and maths. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class WorkDispatcher

@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    @Provides @Singleton
    fun database(@ApplicationContext context: Context): BowlsDatabase =
        Room.databaseBuilder(context, BowlsDatabase::class.java, "bowls.db").build()

    @Provides
    fun matchDao(db: BowlsDatabase): MatchDao = db.matches()

    @Provides
    fun playerDao(db: BowlsDatabase): PlayerDao = db.players()

    @Provides @Singleton
    fun preferences(@ApplicationContext context: Context): DataStore<Preferences> = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        produceFile = { context.preferencesDataStoreFile("settings") },
    )

    @Provides
    fun clock(): Clock = Clock { System.currentTimeMillis() }

    @Provides @WorkDispatcher
    fun workDispatcher(): CoroutineDispatcher = Dispatchers.Default
}
