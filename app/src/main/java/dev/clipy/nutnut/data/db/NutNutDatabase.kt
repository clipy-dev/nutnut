package dev.clipy.nutnut.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [ChatSession::class, ChatMessage::class],
    version = 1,
    exportSchema = false,
)
abstract class NutNutDatabase : RoomDatabase() {
    abstract fun chat(): ChatDao
}
