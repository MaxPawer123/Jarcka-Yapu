package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NasaPowerCacheDao {

    @Query("SELECT * FROM nasa_power_cache WHERE cell_period_key = :cellPeriodKey LIMIT 1")
    suspend fun getByCellPeriodKey(cellPeriodKey: String): NasaPowerCacheEntity?

    @Query("SELECT * FROM nasa_power_cache WHERE cell_period_key = :cellPeriodKey LIMIT 1")
    fun observeByCellPeriodKey(cellPeriodKey: String): Flow<NasaPowerCacheEntity?>

    @Query("SELECT * FROM nasa_power_cache ORDER BY fetched_at_millis DESC")
    fun observeAll(): Flow<List<NasaPowerCacheEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: NasaPowerCacheEntity)

    @Query("DELETE FROM nasa_power_cache WHERE cell_period_key = :cellPeriodKey")
    suspend fun deleteByCellPeriodKey(cellPeriodKey: String)

    @Query("DELETE FROM nasa_power_cache")
    suspend fun clearAll()
}
