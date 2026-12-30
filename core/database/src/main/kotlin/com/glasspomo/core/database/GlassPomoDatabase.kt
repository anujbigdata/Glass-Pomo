package com.glasspomo.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [SessionEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class GlassPomoDatabase : RoomDatabase() {

    abstract fun sessionDao(): SessionDao

    companion object {
        private const val DATABASE_NAME = "glasspomo.db"

        fun create(context: Context): GlassPomoDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                GlassPomoDatabase::class.java,
                DATABASE_NAME,
            ).build()
    }
}
