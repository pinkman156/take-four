package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.RiffEntity
import com.example.data.model.SetlistEntity
import com.example.data.model.SetlistEntryEntity
import com.example.data.model.SongEntity

@Database(
    entities = [
        SongEntity::class,
        SetlistEntity::class,
        SetlistEntryEntity::class,
        RiffEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class TakeFourDatabase : RoomDatabase() {
    abstract fun dao(): TakeFourDao

    companion object {
        @Volatile
        private var INSTANCE: TakeFourDatabase? = null

        fun getInstance(context: Context): TakeFourDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TakeFourDatabase::class.java,
                    "take_four.db",
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
