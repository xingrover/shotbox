package com.shotbox.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.shotbox.app.data.local.dao.ProjectDao
import com.shotbox.app.data.local.dao.SceneDao
import com.shotbox.app.data.local.dao.ShotDao
import com.shotbox.app.data.local.entity.Project
import com.shotbox.app.data.local.entity.Scene
import com.shotbox.app.data.local.entity.Shot

@Database(
    entities = [Project::class, Scene::class, Shot::class],
    version = 2,
    exportSchema = true,
)
abstract class ShotBoxDatabase : RoomDatabase() {

    abstract fun projectDao(): ProjectDao
    abstract fun sceneDao(): SceneDao
    abstract fun shotDao(): ShotDao

    companion object {
        private const val DATABASE_NAME = "shotbox.db"

        /**
         * v1.3: projects gained an optional custom cover image URI. The column is
         * nullable, so existing rows keep working with the generated colour cover.
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE projects ADD COLUMN coverImageUri TEXT")
            }
        }

        @Volatile
        private var instance: ShotBoxDatabase? = null

        fun getInstance(context: Context): ShotBoxDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ShotBoxDatabase::class.java,
                    DATABASE_NAME,
                ).addMigrations(MIGRATION_1_2).build().also { instance = it }
            }
    }
}
