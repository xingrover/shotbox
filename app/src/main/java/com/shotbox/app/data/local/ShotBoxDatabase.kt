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
    version = 3,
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

        /**
         * v1.5: shots gained a project-wide edit order ("剪辑顺序") that is
         * independent from their scene. Existing rows are backfilled so the
         * timeline starts out identical to the scene/shot order.
         */
        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE shots ADD COLUMN editOrder INTEGER NOT NULL DEFAULT 0",
                )
                backfillEditOrder(db)
            }
        }

        /**
         * Walks shots in their legacy scene/shot order and assigns a running
         * editOrder. Uses a plain cursor loop (no window functions) so it also
         * works on the SQLite shipped with API 26/27.
         */
        internal fun backfillEditOrder(db: SupportSQLiteDatabase) {
            val ids = ArrayList<Long>()
            db.query(
                """
                SELECT shots.id FROM shots
                INNER JOIN scenes ON shots.sceneId = scenes.id
                ORDER BY scenes.orderIndex ASC, shots.orderIndex ASC, shots.id ASC
                """.trimIndent(),
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    ids += cursor.getLong(0)
                }
            }
            ids.forEachIndexed { index, shotId ->
                db.execSQL(
                    "UPDATE shots SET editOrder = ? WHERE id = ?",
                    arrayOf<Any>(index, shotId),
                )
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
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build().also { instance = it }
            }
    }
}
