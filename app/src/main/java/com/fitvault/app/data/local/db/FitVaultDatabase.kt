package com.fitvault.app.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        UserProfileEntity::class,
        ClothingItemEntity::class,
        CooldownRuleEntity::class,
        OutfitEntity::class,
        WearLogEntity::class,
        ShoppingRecommendationEntity::class,
        PackingPlanEntity::class,
        MirrorCheckEntity::class,
        WeatherCacheEntity::class,
        HairstyleCheckEntity::class
    ],
    version = 7,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class FitVaultDatabase : RoomDatabase() {
    abstract fun userProfileDao(): UserProfileDao
    abstract fun clothingItemDao(): ClothingItemDao
    abstract fun cooldownRuleDao(): CooldownRuleDao
    abstract fun outfitDao(): OutfitDao
    abstract fun wearLogDao(): WearLogDao
    abstract fun shoppingDao(): ShoppingDao
    abstract fun packingPlanDao(): PackingPlanDao
    abstract fun mirrorCheckDao(): MirrorCheckDao
    abstract fun weatherCacheDao(): WeatherCacheDao
    abstract fun hairstyleCheckDao(): HairstyleCheckDao

    companion object {
        @Volatile
        private var INSTANCE: FitVaultDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE wear_logs ADD COLUMN tryOnImagePath TEXT")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS hairstyle_checks (
                        id TEXT NOT NULL PRIMARY KEY,
                        imagePath TEXT NOT NULL,
                        age INTEGER NOT NULL,
                        dailyLife TEXT NOT NULL,
                        hairNotes TEXT,
                        faceShape TEXT NOT NULL,
                        hairTypeAndDensity TEXT NOT NULL,
                        currentHaircutScore INTEGER NOT NULL,
                        currentHaircutVerdict TEXT NOT NULL,
                        whatsWorking TEXT NOT NULL,
                        quickGroomingTweaks TEXT NOT NULL,
                        suggestionsJson TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE hairstyle_checks ADD COLUMN imagePaths TEXT NOT NULL DEFAULT '[]'")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE packing_plans ADD COLUMN buySuggestionsJson TEXT NOT NULL DEFAULT '[]'")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_profile ADD COLUMN preferGpsForWeather INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN styleGender TEXT NOT NULL DEFAULT 'Unisex'")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN weekdayOccasion TEXT NOT NULL DEFAULT 'College Daily'")
                db.execSQL("ALTER TABLE outfits ADD COLUMN isPinned INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_profile ADD COLUMN displayName TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_profile ADD COLUMN faceShape TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN seasonalPalette TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN ageGroup TEXT NOT NULL DEFAULT '18–25'")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN fitPreference TEXT NOT NULL DEFAULT 'Regular'")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN dailyEnvironment TEXT NOT NULL DEFAULT 'Campus / Casual'")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN climateZone TEXT NOT NULL DEFAULT 'Moderate / Mixed'")
            }
        }

        fun getInstance(context: Context): FitVaultDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(appContext: Context): FitVaultDatabase {
            return Room.databaseBuilder(
                appContext,
                FitVaultDatabase::class.java,
                "fitvault.db"
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            val database = getInstance(appContext)
                            database.cooldownRuleDao().upsertAll(CooldownRuleEntity.defaultRules())
                            if (database.userProfileDao().getProfile() == null) {
                                database.userProfileDao().upsert(UserProfileEntity())
                            }
                        }
                    }
                })
                .build()
        }
    }
}
