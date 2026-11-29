package com.eversorm.weeklyschedule.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.DeleteColumn
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.AutoMigrationSpec
import java.time.LocalDate

/**
 * SQLite cannot store a LocalDate directly, so Room uses these two functions to convert
 * dates to a number (days since 1 Jan 1970) and back.
 */
class Converters {
    @TypeConverter fun dateToLong(date: LocalDate?): Long? = date?.toEpochDay()
    @TypeConverter fun longToDate(value: Long?): LocalDate? = value?.let(LocalDate::ofEpochDay)
}

/**
 * Version 1 -> 2: the "sport" and "weekend only" flags were removed (no more rescheduling
 * rules). Room generates the migration itself; existing data on the phone is kept.
 */
@DeleteColumn.Entries(
    DeleteColumn(tableName = "activities", columnName = "isSport"),
    DeleteColumn(tableName = "activities", columnName = "weekendOnly"),
)
class RemoveRuleFlags : AutoMigrationSpec

/**
 * The database itself. "version" must be increased whenever a table changes, together
 * with a migration so existing data on your phone is kept.
 */
@Database(
    entities = [Activity::class, TemplateSlot::class, Session::class, InitializedWeek::class],
    version = 2,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2, spec = RemoveRuleFlags::class)],
)
@TypeConverters(Converters::class)
abstract class RoutineDatabase : RoomDatabase() {
    abstract fun dao(): RoutineDao

    companion object {
        fun create(context: Context): RoutineDatabase =
            Room.databaseBuilder(context, RoutineDatabase::class.java, "routine.db").build()
    }
}
