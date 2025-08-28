package com.example.bottomsheetapp.RoomDB
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface GroupDao {
    @Insert
    suspend fun insert(group: Group)

    @Query("SELECT * FROM `groups`")
    fun getAllGroups(): Flow<List<Group>>
}
