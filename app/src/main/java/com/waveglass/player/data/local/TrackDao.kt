package com.waveglass.player.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackDao {
    @Query("SELECT * FROM tracks WHERE isLiked = 1 ORDER BY lastPlayedAt DESC")
    fun observeLikedTracks(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE isDownloaded = 1 ORDER BY lastPlayedAt DESC")
    fun observeDownloadedTracks(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks ORDER BY lastPlayedAt DESC LIMIT :limit")
    fun observeRecentTracks(limit: Int = 30): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE id = :id LIMIT 1")
    suspend fun getTrackById(id: String): TrackEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(track: TrackEntity)

    @Query("UPDATE tracks SET isLiked = :liked WHERE id = :id")
    suspend fun setLiked(id: String, liked: Boolean)

    @Query("UPDATE tracks SET isDownloaded = :downloaded, localAudioPath = :audioPath, localVideoClipPath = :videoPath WHERE id = :id")
    suspend fun setDownloadState(id: String, downloaded: Boolean, audioPath: String?, videoPath: String?)

    @Query("UPDATE tracks SET playCount = playCount + 1, preferenceScore = preferenceScore + 1.5, lastPlayedAt = :timestamp WHERE id = :id")
    suspend fun recordCompletion(id: String, timestamp: Long)

    @Query("UPDATE tracks SET skipCount = skipCount + 1, preferenceScore = preferenceScore - 2.0, lastPlayedAt = :timestamp WHERE id = :id")
    suspend fun recordEarlySkip(id: String, timestamp: Long)

    @Query("SELECT * FROM tracks WHERE preferenceScore > 0 ORDER BY preferenceScore DESC LIMIT 15")
    suspend fun getTopPreferredTracks(): List<TrackEntity>

    @Query("SELECT id FROM tracks WHERE skipCount >= 2 AND preferenceScore < -1.0")
    suspend fun getDislikedOrSkippedIds(): List<String>
}
