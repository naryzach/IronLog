package com.naryzach.ironlog.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.naryzach.ironlog.data.Muscle

class Converters {
    @TypeConverter
    fun musclesToString(list: List<Muscle>): String = list.joinToString(",") { it.name }

    @TypeConverter
    fun stringToMuscles(value: String): List<Muscle> =
        value.split(',').mapNotNull { name -> Muscle.entries.firstOrNull { it.name == name.trim() } }
}

@Database(
    entities = [
        ExerciseEntity::class,
        WorkoutEntity::class,
        WorkoutExerciseEntity::class,
        SetEntity::class,
        RoutineEntity::class,
        RoutineExerciseEntity::class,
        ProgramEntity::class,
    ],
    version = 7,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun exerciseDao(): ExerciseDao
    abstract fun workoutDao(): WorkoutDao
    abstract fun routineDao(): RoutineDao
    abstract fun programDao(): ProgramDao

    companion object {
        const val FILE_NAME = "ironlog.db"

        /** 2: supersets - workout exercises that share a supersetId are done back to back. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE workout_exercises ADD COLUMN supersetId TEXT")
            }
        }

        /** 3: detailed routines - a routine exercise can spell out every set (warm-ups, weights, reps). */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE routine_exercises ADD COLUMN setPlan TEXT")
            }
        }

        /** 4: training-weight sets in a workout can dynamically drive percentage-based sets (including warm-ups). */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sets ADD COLUMN isTrainingWeight INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE sets ADD COLUMN trainingWeightPercent REAL")
            }
        }

        /** 5: workouts using Training Max can adjust the entry's TM live while keeping the default TM. */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE workout_exercises ADD COLUMN trainingMaxKg REAL")
                db.execSQL("ALTER TABLE workout_exercises ADD COLUMN defaultTrainingMaxKg REAL")
                db.execSQL("ALTER TABLE sets ADD COLUMN trainingMaxPercent REAL")
            }
        }

        /** 6: editable/tracked built-in exercises + demo builder spec + custom/editable programs. */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE exercises ADD COLUMN demoSpec TEXT")
                db.execSQL("ALTER TABLE exercises ADD COLUMN isModified INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE exercises ADD COLUMN modifiedFields TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `programs` (" +
                        "`id` TEXT NOT NULL, `name` TEXT NOT NULL, `groupName` TEXT NOT NULL, " +
                        "`summary` TEXT NOT NULL, `daysJson` TEXT NOT NULL, " +
                        "`isBuiltIn` INTEGER NOT NULL, `isRemoved` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))",
                )
            }
        }

        /** 7: routines can hold supersets - routine exercises that share a supersetId start the workout as one. */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE routine_exercises ADD COLUMN supersetId TEXT")
            }
        }

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, FILE_NAME)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
                .build()
    }
}
