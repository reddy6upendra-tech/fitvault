package com.fitvault.app.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface UserProfileDao {
    @Query("SELECT * FROM user_profile WHERE id = 1")
    fun observeProfile(): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profile WHERE id = 1")
    suspend fun getProfile(): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: UserProfileEntity)
}

@Dao
interface ClothingItemDao {
    @Query("SELECT * FROM clothing_items ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<ClothingItemEntity>>

    @Query("SELECT * FROM clothing_items ORDER BY createdAt DESC")
    suspend fun getAll(): List<ClothingItemEntity>

    @Query("SELECT * FROM clothing_items WHERE id = :id")
    fun observeById(id: String): Flow<ClothingItemEntity?>

    @Query("SELECT * FROM clothing_items WHERE id = :id")
    suspend fun getById(id: String): ClothingItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: ClothingItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<ClothingItemEntity>)

    @Update
    suspend fun update(item: ClothingItemEntity)

    @Query("UPDATE clothing_items SET availabilityStatus = :status WHERE id = :id")
    suspend fun updateAvailability(id: String, status: String)

    @Query("UPDATE clothing_items SET availabilityStatus = :status WHERE id IN (:ids)")
    suspend fun updateAvailabilityForIds(ids: List<String>, status: String)

    @Query("UPDATE clothing_items SET wearCount = wearCount + 1, lastWornTimestamp = :timestamp WHERE id IN (:ids)")
    suspend fun markItemsWorn(ids: List<String>, timestamp: Long)

    @Query("UPDATE clothing_items SET wearCount = wearCount + 1, lastWornTimestamp = CASE WHEN lastWornTimestamp IS NULL OR :timestamp > lastWornTimestamp THEN :timestamp ELSE lastWornTimestamp END WHERE id IN (:ids)")
    suspend fun markItemsWornOnDate(ids: List<String>, timestamp: Long)

    @Query("UPDATE clothing_items SET availabilityStatus = 'CLEAN' WHERE availabilityStatus = 'IN_LAUNDRY'")
    suspend fun washAllLaundry()

    @Query("DELETE FROM clothing_items WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM clothing_items WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)
}

@Dao
interface CooldownRuleDao {
    @Query("SELECT * FROM cooldown_rules")
    fun observeAll(): Flow<List<CooldownRuleEntity>>

    @Query("SELECT * FROM cooldown_rules")
    suspend fun getAll(): List<CooldownRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rules: List<CooldownRuleEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: CooldownRuleEntity)
}

@Dao
interface OutfitDao {
    @Query("SELECT * FROM outfits ORDER BY isPinned DESC, createdAt DESC")
    fun observeAll(): Flow<List<OutfitEntity>>

    @Query("SELECT * FROM outfits ORDER BY createdAt DESC LIMIT :limit")
    suspend fun getRecent(limit: Int = 30): List<OutfitEntity>

    @Query("SELECT * FROM outfits WHERE id = :id")
    suspend fun getById(id: String): OutfitEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(outfit: OutfitEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(outfits: List<OutfitEntity>)

    @Query("UPDATE outfits SET tryOnImagePath = :path WHERE id = :id")
    suspend fun updateTryOnPath(id: String, path: String?)

    @Query("UPDATE outfits SET itemIds = :itemIds, tryOnImagePath = NULL WHERE id = :id")
    suspend fun updateItemIdsAndClearTryOn(id: String, itemIds: List<String>)

    @Query("UPDATE outfits SET isPinned = :pinned WHERE id = :id")
    suspend fun updatePinned(id: String, pinned: Boolean)

    @Query("UPDATE outfits SET feedbackScore = :score, feedbackNote = :note WHERE id = :id")
    suspend fun updateFeedback(id: String, score: Int, note: String?)

    @Query("SELECT * FROM outfits WHERE feedbackScore = 1 ORDER BY createdAt DESC LIMIT 10")
    suspend fun getLikedOutfits(): List<OutfitEntity>

    @Query("SELECT * FROM outfits WHERE feedbackScore = -1 ORDER BY createdAt DESC LIMIT 10")
    suspend fun getDislikedOutfits(): List<OutfitEntity>

    @Query("SELECT * FROM outfits")
    suspend fun getAll(): List<OutfitEntity>

    @Query("SELECT * FROM outfits WHERE isPinned = 0")
    suspend fun getUnpinned(): List<OutfitEntity>

    @Query("DELETE FROM outfits WHERE isPinned = 0")
    suspend fun deleteUnpinned()

    @Query("DELETE FROM outfits")
    suspend fun deleteAll()

    @Query("DELETE FROM outfits WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface WearLogDao {
    @Query("SELECT * FROM wear_logs ORDER BY dateEpochDay DESC")
    fun observeAll(): Flow<List<WearLogEntity>>

    @Query("SELECT * FROM wear_logs WHERE dateEpochDay >= :sinceEpochDay ORDER BY dateEpochDay DESC")
    suspend fun getSince(sinceEpochDay: Long): List<WearLogEntity>

    @Query("SELECT * FROM wear_logs WHERE dateEpochDay = :epochDay")
    fun observeForDay(epochDay: Long): Flow<List<WearLogEntity>>

    @Query("SELECT * FROM wear_logs WHERE dateEpochDay = :epochDay")
    suspend fun getForDay(epochDay: Long): List<WearLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(log: WearLogEntity)

    @Query("DELETE FROM wear_logs WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface ShoppingDao {
    @Query("SELECT * FROM shopping_recommendations ORDER BY isPurchased ASC, unlocksNewOutfitsCount DESC, createdAt DESC")
    fun observeAll(): Flow<List<ShoppingRecommendationEntity>>

    @Query("DELETE FROM shopping_recommendations WHERE isPurchased = 0")
    suspend fun clearUnpurchased()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<ShoppingRecommendationEntity>)

    @Query("UPDATE shopping_recommendations SET isPurchased = :purchased WHERE id = :id")
    suspend fun setPurchased(id: String, purchased: Boolean)

    @Query("DELETE FROM shopping_recommendations WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface PackingPlanDao {
    @Query("SELECT * FROM packing_plans ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<PackingPlanEntity>>

    @Query("SELECT * FROM packing_plans WHERE id = :id")
    suspend fun getById(id: String): PackingPlanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(plan: PackingPlanEntity)

    @Query("UPDATE packing_plans SET checkedItemIds = :checkedIds WHERE id = :id")
    suspend fun updateCheckedItems(id: String, checkedIds: List<String>)

    @Query("DELETE FROM packing_plans WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface MirrorCheckDao {
    @Query("SELECT * FROM mirror_checks ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<MirrorCheckEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(check: MirrorCheckEntity)

    @Query("DELETE FROM mirror_checks WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface WeatherCacheDao {
    @Query("SELECT * FROM weather_cache WHERE id = 1")
    fun observeWeather(): Flow<WeatherCacheEntity?>

    @Query("SELECT * FROM weather_cache WHERE id = 1")
    suspend fun getWeather(): WeatherCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(weather: WeatherCacheEntity)
}

@Dao
interface HairstyleCheckDao {
    @Query("SELECT * FROM hairstyle_checks ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<HairstyleCheckEntity>>

    @Query("SELECT * FROM hairstyle_checks WHERE id = :id")
    suspend fun getById(id: String): HairstyleCheckEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(check: HairstyleCheckEntity)

    @Query("UPDATE hairstyle_checks SET suggestionsJson = :suggestionsJson WHERE id = :id")
    suspend fun updateSuggestionsJson(id: String, suggestionsJson: String)

    @Query("DELETE FROM hairstyle_checks WHERE id = :id")
    suspend fun deleteById(id: String)
}
