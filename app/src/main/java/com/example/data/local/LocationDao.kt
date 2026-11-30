package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface LocationDao {

    @Query("SELECT * FROM agricultural_locations ORDER BY is_favorite DESC, updated_at_millis DESC")
    fun observeAllLocations(): Flow<List<AgriculturalLocationEntity>>

    @Query("SELECT * FROM agricultural_locations ORDER BY is_favorite DESC, updated_at_millis DESC")
    suspend fun getAllLocations(): List<AgriculturalLocationEntity>

    @Query("SELECT * FROM agricultural_locations WHERE is_active = 1 ORDER BY updated_at_millis DESC LIMIT 1")
    fun observeActiveLocation(): Flow<AgriculturalLocationEntity?>

    @Query("SELECT * FROM agricultural_locations WHERE is_active = 1 ORDER BY updated_at_millis DESC LIMIT 1")
    suspend fun getActiveLocation(): AgriculturalLocationEntity?

    @Query("SELECT * FROM agricultural_locations WHERE id = :locationId LIMIT 1")
    suspend fun getLocationById(locationId: String): AgriculturalLocationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLocation(entity: AgriculturalLocationEntity)

    @Query("UPDATE agricultural_locations SET is_active = 0 WHERE is_active = 1")
    suspend fun clearAllActiveFlags()

    @Transaction
    suspend fun saveAndSetActive(entity: AgriculturalLocationEntity) {
        clearAllActiveFlags()
        upsertLocation(entity.copy(isActive = true, updatedAtMillis = System.currentTimeMillis()))
    }

    @Transaction
    suspend fun activateExistingLocation(locationId: String, updatedAtMillis: Long = System.currentTimeMillis()) {
        val target = getLocationById(locationId) ?: return
        clearAllActiveFlags()
        upsertLocation(target.copy(isActive = true, updatedAtMillis = updatedAtMillis))
    }

    @Query("UPDATE agricultural_locations SET is_favorite = :isFavorite WHERE id = :locationId")
    suspend fun updateFavorite(locationId: String, isFavorite: Boolean)

    @Query("DELETE FROM agricultural_locations WHERE id = :locationId")
    suspend fun deleteLocationById(locationId: String)

    // --- Comunidades registradas manualmente por el usuario ---

    @Query("SELECT * FROM custom_communities WHERE municipality_id = :municipalityId ORDER BY name ASC")
    fun observeCustomCommunities(municipalityId: String): Flow<List<CustomCommunityEntity>>

    @Query("SELECT * FROM custom_communities WHERE municipality_id = :municipalityId ORDER BY name ASC")
    suspend fun getCustomCommunities(municipalityId: String): List<CustomCommunityEntity>

    @Query("SELECT * FROM custom_communities ORDER BY created_at_millis DESC")
    fun observeAllCustomCommunities(): Flow<List<CustomCommunityEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomCommunity(entity: CustomCommunityEntity)

    @Query("DELETE FROM custom_communities WHERE id = :communityId")
    suspend fun deleteCustomCommunityById(communityId: String)
}
