package app.hexavore.core.database.di

import app.hexavore.core.database.HexavoreDatabase
import app.hexavore.core.database.dao.BackupReadDao
import app.hexavore.core.database.dao.BackupWriteDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Les deux DAO de la sauvegarde, qui touche toutes les tables. */
@Module
@InstallIn(SingletonComponent::class)
object BackupDaoModule {
    @Provides
    fun backupReadDao(database: HexavoreDatabase): BackupReadDao = database.backupReadDao()

    @Provides
    fun backupWriteDao(database: HexavoreDatabase): BackupWriteDao = database.backupWriteDao()
}
