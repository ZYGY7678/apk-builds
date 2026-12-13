package com.chayasimchi.smsgroups.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.chayasimchi.smsgroups.models.Group
import com.chayasimchi.smsgroups.models.GroupMember
import com.chayasimchi.smsgroups.models.Message

@Database(entities = [Group::class, GroupMember::class, Message::class], version = 1)
abstract class AppDatabase : RoomDatabase() {
    abstract fun groupDao(): GroupDao
    abstract fun groupMemberDao(): GroupMemberDao
    abstract fun messageDao(): MessageDao

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null
        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "smsgroups_db")
                    .build().also { INSTANCE = it }
            }
        }
    }
}
