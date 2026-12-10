package app.hexavore.core.database.di

import app.hexavore.core.database.HexavoreDatabase
import app.hexavore.core.database.dao.ProgressDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Le DAO de la progression. */
@Module
@InstallIn(SingletonComponent::class)
object ProgressDaoModule {
    @Provides
    fun progressDao(database: HexavoreDatabase): ProgressDao = database.progressDao()
}
