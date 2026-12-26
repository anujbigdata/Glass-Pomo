package com.amarpomo.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [SessionEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class AmarPomoDatabase : RoomDatabase() {

    abstract fun sessionDao(): SessionDao

    companion object {
        private const val DATABASE_NAME = "amarpomo.db"

        fun create(context: Context): AmarPomoDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                AmarPomoDatabase::class.java,
                DATABASE_NAME,
            ).build()
    }
}
