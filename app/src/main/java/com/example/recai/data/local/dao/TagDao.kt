package com.example.recai.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import com.example.recai.data.local.entity.TagEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TagDao {
    @Insert
    fun insertTag(tag: TagEntity): Long

    @androidx.room.Update
    fun updateTag(tag: TagEntity)

    @Delete
    fun deleteTag(tag: TagEntity)

    @Query("SELECT * FROM tags ORDER BY name ASC")
    fun getAllTags(): Flow<List<TagEntity>>
    
    @Query("SELECT * FROM tags WHERE name = :name LIMIT 1")
    fun getTagByName(name: String): TagEntity?
}
