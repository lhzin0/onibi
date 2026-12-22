package yokai.core.migration.migrations

import android.app.Application
import eu.kanade.tachiyomi.data.sync.SyncJob
import yokai.core.migration.Migration
import yokai.core.migration.MigrationContext

class SetupSyncMigration : Migration {
    override val version: Float = Migration.ALWAYS

    override suspend fun invoke(migrationContext: MigrationContext): Boolean {
        val context = migrationContext.get<Application>() ?: return false
        SyncJob.setupTask(context)
        return true
    }
}
