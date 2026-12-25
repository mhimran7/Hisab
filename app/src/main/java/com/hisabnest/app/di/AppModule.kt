package com.hisabnest.app.di

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.hisabnest.app.data.local.AppDatabase
import com.hisabnest.app.data.local.AppMetaDao
import com.hisabnest.app.data.local.MIGRATION_1_2
import com.hisabnest.app.data.local.MIGRATION_2_3
import com.hisabnest.app.data.local.MIGRATION_3_4
import com.hisabnest.app.data.local.MIGRATION_4_5
import com.hisabnest.app.data.local.MIGRATION_5_6
import com.hisabnest.app.data.local.MIGRATION_6_7
import com.hisabnest.app.data.local.MIGRATION_7_8
import com.hisabnest.app.data.local.MIGRATION_8_9
import com.hisabnest.app.data.local.MIGRATION_9_10
import com.hisabnest.app.data.local.MIGRATION_10_11
import com.hisabnest.app.data.local.ProfileDao
import com.hisabnest.app.data.prefs.SecureStore
import com.hisabnest.app.data.prefs.SettingsStore
import dagger.Module
import dagger.hilt.EntryPoint
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
        secureStore: SecureStore
    ): AppDatabase {
        System.loadLibrary("sqlcipher")
        val factory = SupportOpenHelperFactory(secureStore.databasePassphrase())
        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "hisabnest.db"
        )
            .openHelperFactory(factory)
            .addMigrations(
                MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4,
                MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8,
                MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11
            )
            .addCallback(object : RoomDatabase.Callback() {
                // Fresh installs never run MIGRATION_10_11, and a
                // restored pre-profiles backup has no profiles rows:
                // guarantee the default Personal profile always exists.
                override fun onOpen(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "INSERT OR IGNORE INTO `profiles` " +
                            "(`id`, `name`, `type`, `icon`, `color`, " +
                            "`createdAt`, `updatedAt`) VALUES " +
                            "('personal', 'Personal', 'PERSONAL', 'person', " +
                            "'#0F6B5B', " +
                            "CAST(strftime('%s', 'now') AS INTEGER) * 1000, " +
                            "CAST(strftime('%s', 'now') AS INTEGER) * 1000)"
                    )
                }
            })
            .build()
    }

    @Provides
    fun provideAppMetaDao(database: AppDatabase): AppMetaDao = database.appMetaDao()

    @Provides
    fun provideProfileDao(database: AppDatabase): ProfileDao = database.profileDao()
}

/**
 * M7: lets the home-screen widget providers (created by the system,
 * not Hilt) reach the database and settings.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun database(): AppDatabase
    fun settingsStore(): SettingsStore
}
