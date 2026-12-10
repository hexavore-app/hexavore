package app.hexavore.data.backup.di

import android.content.Context
import app.hexavore.data.backup.InternalBackupTarget
import app.hexavore.data.backup.JsonSnapshotCodec
import app.hexavore.data.backup.RoomSnapshotStore
import app.hexavore.data.backup.ZipSnapshotArchive
import app.hexavore.domain.backup.BackupTarget
import app.hexavore.domain.backup.SnapshotArchive
import app.hexavore.domain.backup.SnapshotCodec
import app.hexavore.domain.backup.SnapshotStore
import app.hexavore.domain.concurrency.DispatcherProvider
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Qualifier
import javax.inject.Singleton

/** La cible de la copie de sécurité : le même port, pour un autre usage. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class SafetyCopy

/** Les ports de la sauvegarde. */
@Module
@InstallIn(SingletonComponent::class)
internal object BackupModule {
    @Provides
    fun store(store: RoomSnapshotStore): SnapshotStore = store

    @Provides
    fun codec(codec: JsonSnapshotCodec): SnapshotCodec = codec

    /** L'archive, qui emprunte le codec. */
    @Provides
    fun archive(archive: ZipSnapshotArchive): SnapshotArchive = archive

    /** La copie de sécurité reste dans le stockage interne de cet appareil. */
    @Provides
    @Singleton
    @SafetyCopy
    fun safetyCopy(@ApplicationContext context: Context, dispatchers: DispatcherProvider): BackupTarget =
        InternalBackupTarget(context = context, dispatchers = dispatchers, name = SAFETY_DIRECTORY)
}

private const val SAFETY_DIRECTORY = "backups"
