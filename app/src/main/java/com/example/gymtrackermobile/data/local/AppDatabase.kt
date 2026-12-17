package com.example.gymtrackermobile.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.gymtrackermobile.model.ExerciseEntity
import com.example.gymtrackermobile.model.UserFavoriteEntity
import com.example.gymtrackermobile.model.WorkoutEntity
import com.example.gymtrackermobile.model.WorkoutSetEntity

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `user_favorites` (
                `userId` TEXT NOT NULL,
                `exerciseId` TEXT NOT NULL,
                PRIMARY KEY(`userId`, `exerciseId`)
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_user_favorites_userId` ON `user_favorites` (`userId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_user_favorites_exerciseId` ON `user_favorites` (`exerciseId`)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `workout_sets_new` (
                `id` TEXT NOT NULL,
                `workoutId` TEXT NOT NULL,
                `exerciseId` TEXT NOT NULL,
                `exerciseName` TEXT NOT NULL,
                `setNumber` INTEGER NOT NULL,
                `weightKg` REAL NOT NULL,
                `reps` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                PRIMARY KEY(`id`),
                FOREIGN KEY(`workoutId`) REFERENCES `workouts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO `workout_sets_new` (`id`, `workoutId`, `exerciseId`, `exerciseName`, `setNumber`, `weightKg`, `reps`, `createdAt`)
            SELECT CAST(`id` AS TEXT), `workoutId`, `exerciseId`, `exerciseName`, `setNumber`, `weightKg`, `reps`, `createdAt`
            FROM `workout_sets`
            """.trimIndent()
        )
        db.execSQL("DROP TABLE `workout_sets`")
        db.execSQL("ALTER TABLE `workout_sets_new` RENAME TO `workout_sets`")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_workout_sets_workoutId` ON `workout_sets` (`workoutId`)")
    }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE workouts ADD COLUMN deletedAt INTEGER")
        db.execSQL("ALTER TABLE workouts ADD COLUMN needsSync INTEGER NOT NULL DEFAULT 1")
    }
}

@Database(
    entities = [
        ExerciseEntity::class,
        WorkoutEntity::class,
        WorkoutSetEntity::class,
        UserFavoriteEntity::class
    ],
    version = 3,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun exerciseDao(): ExerciseDao
    abstract fun workoutDao(): WorkoutDao
    abstract fun userFavoriteDao(): UserFavoriteDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "gym_tracker.db"
                )
                    .addMigrations(MIGRATION_2_3, MIGRATION_3_4)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
