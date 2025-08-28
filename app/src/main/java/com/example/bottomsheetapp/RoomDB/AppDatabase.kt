package com.example.bottomsheetapp.RoomDB

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [Group::class], version = 1)
abstract class AppDatabase : RoomDatabase() {
    abstract fun groupDao(): GroupDao
}