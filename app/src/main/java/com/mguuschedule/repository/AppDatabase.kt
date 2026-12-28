package com.mguuschedule.repository

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.mguuschedule.model.LessonEntity

@Database(
    entities = [
        LessonEntity::class,
        NotificationEntity::class,
        LessonNoteEntity::class,
        LessonTaskEntity::class,
        LessonMaterialEntity::class,
        RatingEntity::class
    ],
    version = 8,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun scheduleDao(): ScheduleDao
    abstract fun notificationDao(): NotificationDao
    abstract fun lessonAddonsDao(): LessonAddonsDao
    abstract fun ratingDao(): RatingDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `lessons_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `date` TEXT NOT NULL,
                        `lessonNumber` INTEGER NOT NULL,
                        `startTime` TEXT NOT NULL,
                        `endTime` TEXT NOT NULL,
                        `subject` TEXT NOT NULL,
                        `teacher` TEXT NOT NULL,
                        `classroom` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        `subgroup` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `lessons_new` (`id`, `date`, `lessonNumber`, `startTime`, `endTime`, `subject`, `teacher`, `classroom`, `type`, `subgroup`)
                    SELECT `id`, `date`, `lessonNumber`, `startTime`, `endTime`, `subject`, `teacher`, `classroom`, `type`, '' FROM `lessons`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `lessons`")
                db.execSQL("ALTER TABLE `lessons_new` RENAME TO `lessons`")
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_lessons_date_lessonNumber_startTime_subgroup_subject` ON `lessons` (`date`, `lessonNumber`, `startTime`, `subgroup`, `subject`)"
                )
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "schedule_database"
                )
                .addMigrations(MIGRATION_7_8)
                .fallbackToDestructiveMigrationOnDowngrade()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
