package app.hexavore.di

import app.hexavore.data.backup.di.SafetyCopy
import app.hexavore.domain.backup.BackupTarget
import app.hexavore.domain.backup.SnapshotArchive
import app.hexavore.domain.backup.SnapshotCodec
import app.hexavore.domain.backup.SnapshotStore
import app.hexavore.domain.backup.StoredPreferences
import app.hexavore.domain.diary.DishPhotos
import app.hexavore.domain.time.Clock
import app.hexavore.domain.usecase.CreateBackup
import app.hexavore.domain.usecase.EraseEverything
import app.hexavore.domain.usecase.ExportArchive
import app.hexavore.domain.usecase.ExportBackup
import app.hexavore.domain.usecase.RestoreArchive
import app.hexavore.domain.usecase.UndoRestore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Les cas d'usage de la sauvegarde. */
@Module
@InstallIn(SingletonComponent::class)
object BackupUseCaseModule {
    @Provides
    fun exportBackup(store: SnapshotStore, codec: SnapshotCodec): ExportBackup = ExportBackup(store, codec)

    @Provides
    fun createBackup(export: ExportBackup, clock: Clock): CreateBackup = CreateBackup(export, clock)

    /**
     * L'archive que l'utilisateur emporte, photos comprises et en flux. [exportBackup] ne
     * porte que le journal, pour la copie de sécurité interne.
     */
    @Provides
    fun exportArchive(store: SnapshotStore, archive: SnapshotArchive): ExportArchive = ExportArchive(store, archive)

    @Provides
    fun restoreArchive(
        store: SnapshotStore,
        archive: SnapshotArchive,
        createBackup: CreateBackup,
        @SafetyCopy safety: BackupTarget,
        clock: Clock,
    ): RestoreArchive = RestoreArchive(store, archive, createBackup, safety, clock)

    /** Le retour sur la copie de sécurité que [restoreArchive] laisse derrière elle. */
    @Provides
    fun undoRestore(
        store: SnapshotStore,
        codec: SnapshotCodec,
        createBackup: CreateBackup,
        @SafetyCopy safety: BackupTarget,
    ): UndoRestore = UndoRestore(store, codec, createBackup, safety)

    /** La copie de sécurité part avec le reste : c'est le journal entier. */
    @Provides
    fun eraseEverything(
        store: SnapshotStore,
        preferences: StoredPreferences,
        photos: DishPhotos,
        @SafetyCopy safety: BackupTarget,
    ): EraseEverything = EraseEverything(store, preferences, photos, safety)
}
