package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.ClothingItemDao
import com.example.data.local.dao.OutfitDao
import com.example.data.local.dao.SyncQueueDao
import com.example.data.local.dao.TryOnPreviewDao
import com.example.data.local.dao.UserProfileDao
import com.example.data.local.dao.WeeklyScheduleDao
import com.example.data.local.dao.WearHistoryDao
import com.example.data.local.dao.ShoppingItemDao
import com.example.data.local.dao.ShoppingBudgetDao
import com.example.data.local.dao.OutfitFeedbackDao
import com.example.data.local.entity.ClothingItemEntity
import com.example.data.local.entity.OutfitEntity
import com.example.data.local.entity.OutfitItemEntity
import com.example.data.local.entity.SyncQueueEntity
import com.example.data.local.entity.TryOnPreviewEntity
import com.example.data.local.entity.UserProfileEntity
import com.example.data.local.entity.WeeklyScheduleEntity
import com.example.data.local.entity.WearHistoryEntity
import com.example.data.local.entity.ShoppingItemEntity
import com.example.data.local.entity.ShoppingBudgetEntity
import com.example.data.local.entity.TripEntity
import com.example.data.local.dao.TripDao
import com.example.data.local.entity.OutfitFeedbackEntity

/**
 * Main Room database for WearWise.
 *
 * Version history:
 *  1 → 2: Added sync_queue table for offline-first sync tracking.
 *  2 → 3: Try-on saved looks and garment summary columns.
 * 18 → 19: Planner activity time for time-specific weather forecasts.
 * 19 → 20: Shopping quantity, purchase tracking, soft deletes, and budgets.
 * 22 → 23: Normalize the planner activity-time default while preserving schedule rows.
 * 22 → 23: Repair weekly schedule activity-time default schema.
 */
@Database(
    entities = [
        UserProfileEntity::class,
        ClothingItemEntity::class,
        OutfitEntity::class,
        OutfitItemEntity::class,
        TryOnPreviewEntity::class,
        WeeklyScheduleEntity::class,
        SyncQueueEntity::class,
        WearHistoryEntity::class,
        ShoppingItemEntity::class,
        ShoppingBudgetEntity::class,
        TripEntity::class,
        OutfitFeedbackEntity::class
    ],
    version = 24,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userProfileDao(): UserProfileDao
    abstract fun clothingItemDao(): ClothingItemDao
    abstract fun outfitDao(): OutfitDao
    abstract fun tryOnPreviewDao(): TryOnPreviewDao
    abstract fun weeklyScheduleDao(): WeeklyScheduleDao
    abstract fun wearHistoryDao(): WearHistoryDao
    abstract fun shoppingItemDao(): ShoppingItemDao
    abstract fun shoppingBudgetDao(): ShoppingBudgetDao
    abstract fun syncQueueDao(): SyncQueueDao
    abstract fun tripDao(): TripDao
    abstract fun outfitFeedbackDao(): OutfitFeedbackDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        /**
         * Non-destructive migration from version 1 → 2.
         * Adds the sync_queue table while preserving all existing data.
         */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS sync_queue (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        operation TEXT NOT NULL,
                        entityType TEXT NOT NULL,
                        entityId INTEGER NOT NULL,
                        attemptCount INTEGER NOT NULL DEFAULT 0,
                        lastAttemptAt INTEGER NOT NULL DEFAULT 0,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE try_on_previews ADD COLUMN isSavedLook INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE try_on_previews ADD COLUMN garmentSummary TEXT"
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE clothing_items ADD COLUMN subcategory TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE clothing_items ADD COLUMN brand TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE clothing_items ADD COLUMN size TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE clothing_items ADD COLUMN occasion TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE clothing_items ADD COLUMN description TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE clothing_items ADD COLUMN remoteId TEXT")
                db.execSQL("ALTER TABLE clothing_items ADD COLUMN imageStoragePath TEXT")
                db.execSQL("ALTER TABLE clothing_items ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE clothing_items ADD COLUMN imageUrl TEXT")
                db.execSQL("ALTER TABLE clothing_items ADD COLUMN pattern TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE clothing_items ADD COLUMN ownerUid TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE outfits ADD COLUMN ownerUid TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE clothing_items ADD COLUMN catalogAssetName TEXT")
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE weekly_schedules ADD COLUMN dateIso TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE weekly_schedules ADD COLUMN outfitId INTEGER")
                db.execSQL("ALTER TABLE weekly_schedules ADD COLUMN occasion TEXT NOT NULL DEFAULT 'Everyday'")
                db.execSQL("ALTER TABLE weekly_schedules ADD COLUMN reminderEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE weekly_schedules ADD COLUMN reminderTimeMinutes INTEGER NOT NULL DEFAULT 480")
                db.execSQL("ALTER TABLE weekly_schedules ADD COLUMN notes TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE weekly_schedules ADD COLUMN wornAtEpochMillis INTEGER")
                db.execSQL("ALTER TABLE weekly_schedules ADD COLUMN ownerUid TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""CREATE TABLE IF NOT EXISTS wear_history (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    outfitId INTEGER NOT NULL,
                    outfitTitle TEXT NOT NULL,
                    clothingItemIds TEXT NOT NULL,
                    wornAtEpochMillis INTEGER NOT NULL,
                    occasion TEXT NOT NULL,
                    ownerUid TEXT NOT NULL DEFAULT ''
                )""".trimIndent())
            }
        }

        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""CREATE TABLE IF NOT EXISTS shopping_items (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    remoteId TEXT,
                    ownerUid TEXT NOT NULL DEFAULT '',
                    name TEXT NOT NULL,
                    category TEXT NOT NULL,
                    estimatedPrice REAL NOT NULL DEFAULT 0.0,
                    currency TEXT NOT NULL DEFAULT 'USD',
                    shoppingUrl TEXT NOT NULL DEFAULT '',
                    reason TEXT NOT NULL DEFAULT '',
                    priority TEXT NOT NULL DEFAULT 'MEDIUM',
                    status TEXT NOT NULL DEFAULT 'NEEDED',
                    favorite INTEGER NOT NULL DEFAULT 0,
                    createdAt INTEGER NOT NULL,
                    updatedAt INTEGER NOT NULL
                )""".trimIndent())
            }
        }

        private val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_profiles ADD COLUMN colorSeason TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE user_profiles ADD COLUMN skinUndertone TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE user_profiles ADD COLUMN hairColorAnalyzed TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE user_profiles ADD COLUMN eyeColorAnalyzed TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE user_profiles ADD COLUMN recommendedColors TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE user_profiles ADD COLUMN colorsToAvoid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE user_profiles ADD COLUMN colorAnalysisRationale TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE user_profiles ADD COLUMN colorAnalysisPhotoPath TEXT")
                db.execSQL("""CREATE TABLE IF NOT EXISTS outfit_feedback (
                    feedbackId INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    ownerUid TEXT NOT NULL, outfitId INTEGER NOT NULL, rating INTEGER,
                    reaction TEXT, comment TEXT NOT NULL, outfitTitle TEXT NOT NULL,
                    occasion TEXT NOT NULL, style TEXT NOT NULL, colors TEXT NOT NULL,
                    categories TEXT NOT NULL, itemNames TEXT NOT NULL,
                    createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, synced INTEGER NOT NULL DEFAULT 0)""".trimIndent())
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_outfit_feedback_ownerUid_outfitId ON outfit_feedback(ownerUid, outfitId)")
            }
        }

        private val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""CREATE TABLE IF NOT EXISTS trips (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    destination TEXT NOT NULL,
                    departureDate TEXT NOT NULL,
                    returnDate TEXT NOT NULL,
                    weatherPreference TEXT NOT NULL,
                    occasion TEXT NOT NULL,
                    packingListJson TEXT NOT NULL,
                    itineraryJson TEXT NOT NULL,
                    ownerUid TEXT NOT NULL DEFAULT '',
                    createdAt INTEGER NOT NULL
                )""".trimIndent())
                db.execSQL("ALTER TABLE outfit_feedback ADD COLUMN deleted INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE outfits ADD COLUMN colorCompatibilityExplanation TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE outfits ADD COLUMN occasionSuitability TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE trips ADD COLUMN destinationLat REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE trips ADD COLUMN destinationLng REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE trips ADD COLUMN repackingAlert TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE trips ADD COLUMN originLat REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE trips ADD COLUMN originLng REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE trips ADD COLUMN travelDistanceKm REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE trips ADD COLUMN travelDurationHours REAL DEFAULT NULL")
            }
        }

        private val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE trips ADD COLUMN transportMode TEXT NOT NULL DEFAULT 'Car'")
            }
        }

        private val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                if (!hasProfileColumn(db, "recommendedColorHexes")) {
                    db.execSQL("ALTER TABLE user_profiles ADD COLUMN recommendedColorHexes TEXT NOT NULL DEFAULT ''")
                }
                if (!hasProfileColumn(db, "colorsToAvoidHexes")) {
                    db.execSQL("ALTER TABLE user_profiles ADD COLUMN colorsToAvoidHexes TEXT NOT NULL DEFAULT ''")
                }
            }
        }

        private val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Some version-16 installs predate the personal-color hex migration. Add
                // only missing fields so values already stored by 15 -> 16 remain intact.
                if (!hasProfileColumn(db, "recommendedColorHexes")) {
                    db.execSQL("ALTER TABLE user_profiles ADD COLUMN recommendedColorHexes TEXT NOT NULL DEFAULT ''")
                }
                if (!hasProfileColumn(db, "colorsToAvoidHexes")) {
                    db.execSQL("ALTER TABLE user_profiles ADD COLUMN colorsToAvoidHexes TEXT NOT NULL DEFAULT ''")
                }

                db.execSQL(
                    """
                    CREATE TABLE user_profiles_new (
                        id INTEGER NOT NULL,
                        ownerUid TEXT NOT NULL,
                        firstName TEXT NOT NULL,
                        nickname TEXT NOT NULL,
                        email TEXT NOT NULL,
                        ageRange TEXT NOT NULL,
                        gender TEXT NOT NULL,
                        country TEXT NOT NULL,
                        region TEXT NOT NULL,
                        profession TEXT NOT NULL,
                        dressEnvironment TEXT NOT NULL,
                        stylePreferences TEXT NOT NULL,
                        favoriteColors TEXT NOT NULL,
                        avoidedColors TEXT NOT NULL,
                        commonOccasions TEXT NOT NULL,
                        climate TEXT NOT NULL,
                        silhouetteArchetype TEXT NOT NULL,
                        profileImage TEXT,
                        profileImageRes INTEGER,
                        colorSeason TEXT NOT NULL,
                        skinUndertone TEXT NOT NULL,
                        hairColorAnalyzed TEXT NOT NULL,
                        eyeColorAnalyzed TEXT NOT NULL,
                        recommendedColors TEXT NOT NULL,
                        recommendedColorHexes TEXT NOT NULL DEFAULT '',
                        colorsToAvoid TEXT NOT NULL,
                        colorsToAvoidHexes TEXT NOT NULL DEFAULT '',
                        colorAnalysisRationale TEXT NOT NULL,
                        colorAnalysisPhotoPath TEXT,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        PRIMARY KEY(id, ownerUid)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO user_profiles_new (
                        id, ownerUid, firstName, nickname, email, ageRange, gender,
                        country, region, profession, dressEnvironment, stylePreferences,
                        favoriteColors, avoidedColors, commonOccasions, climate,
                        silhouetteArchetype, profileImage, profileImageRes, colorSeason,
                        skinUndertone, hairColorAnalyzed, eyeColorAnalyzed,
                        recommendedColors, recommendedColorHexes, colorsToAvoid,
                        colorsToAvoidHexes, colorAnalysisRationale, colorAnalysisPhotoPath,
                        createdAt, updatedAt
                    )
                    SELECT
                        id, '', firstName, nickname, email, ageRange, gender,
                        country, region, profession, dressEnvironment, stylePreferences,
                        favoriteColors, avoidedColors, commonOccasions, climate,
                        silhouetteArchetype, profileImage, profileImageRes, colorSeason,
                        skinUndertone, hairColorAnalyzed, eyeColorAnalyzed,
                        recommendedColors, recommendedColorHexes, colorsToAvoid,
                        colorsToAvoidHexes, colorAnalysisRationale, colorAnalysisPhotoPath,
                        createdAt, updatedAt
                    FROM user_profiles
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE user_profiles")
                db.execSQL("ALTER TABLE user_profiles_new RENAME TO user_profiles")
            }
        }

        private val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Clear only the complete legacy demo profile. Matching common values
                // independently could erase legitimate profile data.
                db.execSQL(
                    """
                    UPDATE user_profiles
                    SET email = '',
                        country = '',
                        region = '',
                        profession = '',
                        dressEnvironment = '',
                        stylePreferences = '',
                        favoriteColors = '',
                        avoidedColors = '',
                        commonOccasions = '',
                        climate = '',
                        silhouetteArchetype = ''
                    WHERE id = 1
                      AND ownerUid = ''
                      AND email = 'yared@institution.edu'
                      AND country = 'United States'
                      AND region = 'Cambridge, MA'
                      AND profession = 'Academic & Research'
                      AND dressEnvironment = 'University / Research'
                      AND stylePreferences = 'Smart Casual'
                      AND favoriteColors = 'Deep Navy,Charcoal'
                      AND avoidedColors = 'Neon Yellow'
                      AND commonOccasions = 'Work,Everyday'
                      AND climate = 'Temperate'
                      AND silhouetteArchetype = 'Athletic Lean'
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_18_19 = object : Migration(18, 19) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE weekly_schedules ADD COLUMN activityTimeMinutes INTEGER NOT NULL DEFAULT 540")
            }
        }

        private val MIGRATION_19_20 = object : Migration(19, 20) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE shopping_items ADD COLUMN quantity INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE shopping_items ADD COLUMN actualPrice REAL")
                db.execSQL("ALTER TABLE shopping_items ADD COLUMN purchasedAt INTEGER")
                db.execSQL("ALTER TABLE shopping_items ADD COLUMN isDeleted INTEGER NOT NULL DEFAULT 0")
                db.execSQL("""CREATE TABLE IF NOT EXISTS shopping_budgets (
                    ownerUid TEXT NOT NULL PRIMARY KEY,
                    amount REAL NOT NULL DEFAULT 0.0,
                    currency TEXT NOT NULL DEFAULT 'USD',
                    updatedAt INTEGER NOT NULL DEFAULT 0
                )""".trimIndent())
                repairShoppingItemsDefaults(db)
            }
        }

        /** Preserves all existing wardrobe records as the Men collection. */
        private val MIGRATION_20_21 = object : Migration(20, 21) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE clothing_items ADD COLUMN collection TEXT NOT NULL DEFAULT 'Men'")
            }
        }

        private fun hasProfileColumn(db: SupportSQLiteDatabase, column: String): Boolean =
            db.query("PRAGMA table_info(user_profiles)").use { cursor ->
                val nameColumn = cursor.getColumnIndex("name")
                nameColumn >= 0 && buildList {
                    while (cursor.moveToNext()) add(cursor.getString(nameColumn))
                }.contains(column)
            }

        /**
         * Repairs version-21 databases created by either branch. Each operation checks the live
         * schema first, so databases that already contain a field are left unchanged.
         */
        private val MIGRATION_21_22 = object : Migration(21, 22) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val hasCollectionColumn = db.query("PRAGMA table_info(clothing_items)").use { cursor ->
                    val nameIndex = cursor.getColumnIndex("name")
                    var found = false
                    if (nameIndex >= 0) {
                        while (cursor.moveToNext()) {
                            if (cursor.getString(nameIndex) == "collection") {
                                found = true
                                break
                            }
                        }
                    }
                    found
                }
                if (!hasCollectionColumn) {
                    db.execSQL("ALTER TABLE clothing_items ADD COLUMN collection TEXT NOT NULL DEFAULT 'Men'")
                }
                if (!hasProfileColumn(db, "recommendedColorHexes")) {
                    db.execSQL("ALTER TABLE user_profiles ADD COLUMN recommendedColorHexes TEXT NOT NULL DEFAULT ''")
                }
                if (!hasProfileColumn(db, "colorsToAvoidHexes")) {
                    db.execSQL("ALTER TABLE user_profiles ADD COLUMN colorsToAvoidHexes TEXT NOT NULL DEFAULT ''")
                }
            }
        }

        /**
         * Rebuilds weekly_schedules so version-22 databases created before the declared
         * activityTimeMinutes default was added match Room's current schema. Every row and
         * activity time is copied unchanged.
         */
        private val MIGRATION_22_23 = object : Migration(22, 23) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE weekly_schedules RENAME TO weekly_schedules_v22")
                db.execSQL(
                    """
                    CREATE TABLE weekly_schedules_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        dayOfWeek TEXT NOT NULL,
                        dateDay INTEGER NOT NULL,
                        title TEXT NOT NULL,
                        weatherForecast TEXT NOT NULL,
                        formalityBadge TEXT NOT NULL,
                        outfitTitle TEXT NOT NULL,
                        outfitSubtitle TEXT NOT NULL,
                        outfitImageRes INTEGER,
                        isToday INTEGER NOT NULL,
                        isWorn INTEGER NOT NULL,
                        isUnscheduled INTEGER NOT NULL,
                        dateIso TEXT NOT NULL,
                        outfitId INTEGER,
                        occasion TEXT NOT NULL,
                        reminderEnabled INTEGER NOT NULL,
                        reminderTimeMinutes INTEGER NOT NULL,
                        activityTimeMinutes INTEGER NOT NULL DEFAULT 540,
                        notes TEXT NOT NULL,
                        wornAtEpochMillis INTEGER,
                        ownerUid TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO weekly_schedules_new (
                        id, dayOfWeek, dateDay, title, weatherForecast, formalityBadge,
                        outfitTitle, outfitSubtitle, outfitImageRes, isToday, isWorn,
                        isUnscheduled, dateIso, outfitId, occasion, reminderEnabled,
                        reminderTimeMinutes, activityTimeMinutes, notes, wornAtEpochMillis, ownerUid
                    )
                    SELECT
                        id, dayOfWeek, dateDay, title, weatherForecast, formalityBadge,
                        outfitTitle, outfitSubtitle, outfitImageRes, isToday, isWorn,
                        isUnscheduled, dateIso, outfitId, occasion, reminderEnabled,
                        reminderTimeMinutes, activityTimeMinutes, notes, wornAtEpochMillis, ownerUid
                    FROM weekly_schedules_v22
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE weekly_schedules_v22")
                db.execSQL("ALTER TABLE weekly_schedules_new RENAME TO weekly_schedules")

                db.execSQL("ALTER TABLE shopping_items RENAME TO shopping_items_v22")
                db.execSQL(
                    """
                    CREATE TABLE shopping_items_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        remoteId TEXT,
                        ownerUid TEXT NOT NULL,
                        name TEXT NOT NULL,
                        category TEXT NOT NULL,
                        estimatedPrice REAL NOT NULL,
                        currency TEXT NOT NULL,
                        shoppingUrl TEXT NOT NULL,
                        reason TEXT NOT NULL,
                        priority TEXT NOT NULL,
                        status TEXT NOT NULL,
                        favorite INTEGER NOT NULL,
                        quantity INTEGER NOT NULL DEFAULT 1,
                        actualPrice REAL,
                        purchasedAt INTEGER,
                        isDeleted INTEGER NOT NULL DEFAULT 0,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
        private fun getColumnDefaultValue(db: SupportSQLiteDatabase, table: String, column: String): String? =
            db.query("PRAGMA table_info(`$table`)").use { cursor ->
                val nameIndex = cursor.getColumnIndex("name")
                val dfltIndex = cursor.getColumnIndex("dflt_value")
                if (nameIndex >= 0 && dfltIndex >= 0) {
                    while (cursor.moveToNext()) {
                        if (cursor.getString(nameIndex) == column) {
                            return cursor.getString(dfltIndex)
                        }
                    }
                }
                null
            }

        private fun repairClothingItemsCollection(db: SupportSQLiteDatabase) {
            val dflt = getColumnDefaultValue(db, "clothing_items", "collection")
            if (dflt != "'Men'") {
                val hasCollectionColumn = dflt != null
                val selectCollection = if (hasCollectionColumn) "COALESCE(collection, 'Men')" else "'Men'"
                db.execSQL(
                    """
                    CREATE TABLE clothing_items_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        userId INTEGER NOT NULL,
                        name TEXT NOT NULL,
                        category TEXT NOT NULL,
                        color TEXT NOT NULL,
                        style TEXT NOT NULL,
                        season TEXT NOT NULL,
                        formality TEXT NOT NULL,
                        formalityScore INTEGER NOT NULL,
                        fabric TEXT NOT NULL,
                        isFavorite INTEGER NOT NULL,
                        imageRes INTEGER,
                        imageUri TEXT,
                        wearCount INTEGER NOT NULL,
                        lastWornDate TEXT,
                        createdAt INTEGER NOT NULL,
                        subcategory TEXT NOT NULL,
                        brand TEXT NOT NULL,
                        size TEXT NOT NULL,
                        occasion TEXT NOT NULL,
                        description TEXT NOT NULL,
                        remoteId TEXT,
                        imageStoragePath TEXT,
                        updatedAt INTEGER NOT NULL,
                        imageUrl TEXT,
                        pattern TEXT NOT NULL,
                        ownerUid TEXT NOT NULL,
                        catalogAssetName TEXT,
                        collection TEXT NOT NULL DEFAULT 'Men'
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO shopping_items_new (
                        id, remoteId, ownerUid, name, category, estimatedPrice, currency,
                        shoppingUrl, reason, priority, status, favorite, quantity, actualPrice,
                        purchasedAt, isDeleted, createdAt, updatedAt
                    )
                    SELECT
                        id, remoteId, ownerUid, name, category, estimatedPrice, currency,
                        shoppingUrl, reason, priority, status, favorite, quantity, actualPrice,
                        purchasedAt, isDeleted, createdAt, updatedAt
                    FROM shopping_items_v22
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE shopping_items_v22")
                db.execSQL("ALTER TABLE shopping_items_new RENAME TO shopping_items")

                db.execSQL("ALTER TABLE trips RENAME TO trips_v22")
                db.execSQL(
                    """
                    CREATE TABLE trips_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        destination TEXT NOT NULL,
                        departureDate TEXT NOT NULL,
                        returnDate TEXT NOT NULL,
                        weatherPreference TEXT NOT NULL,
                        occasion TEXT NOT NULL,
                        packingListJson TEXT NOT NULL,
                        itineraryJson TEXT NOT NULL,
                        ownerUid TEXT NOT NULL DEFAULT '',
                        createdAt INTEGER NOT NULL,
                        destinationLat REAL DEFAULT NULL,
                        destinationLng REAL DEFAULT NULL,
                        repackingAlert TEXT NOT NULL DEFAULT '',
                        originLat REAL DEFAULT NULL,
                        originLng REAL DEFAULT NULL,
                        travelDistanceKm REAL DEFAULT NULL,
                        travelDurationHours REAL DEFAULT NULL,
                        transportMode TEXT NOT NULL DEFAULT 'Car'
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO trips_new (
                        id, destination, departureDate, returnDate, weatherPreference, occasion,
                        packingListJson, itineraryJson, ownerUid, createdAt, destinationLat,
                        destinationLng, repackingAlert, originLat, originLng, travelDistanceKm,
                        travelDurationHours, transportMode
                    )
                    SELECT
                        id, destination, departureDate, returnDate, weatherPreference, occasion,
                        packingListJson, itineraryJson, ownerUid, createdAt, destinationLat,
                        destinationLng, repackingAlert, originLat, originLng, travelDistanceKm,
                        travelDurationHours, transportMode
                    FROM trips_v22
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE trips_v22")
                db.execSQL("ALTER TABLE trips_new RENAME TO trips")
                    INSERT INTO clothing_items_new (
                        id, userId, name, category, color, style, season, formality,
                        formalityScore, fabric, isFavorite, imageRes, imageUri, wearCount,
                        lastWornDate, createdAt, subcategory, brand, size, occasion,
                        description, remoteId, imageStoragePath, updatedAt, imageUrl,
                        pattern, ownerUid, catalogAssetName, collection
                    )
                    SELECT
                        id, userId, name, category, color, style, season, formality,
                        formalityScore, fabric, isFavorite, imageRes, imageUri, wearCount,
                        lastWornDate, createdAt, subcategory, brand, size, occasion,
                        description, remoteId, imageStoragePath, updatedAt, imageUrl,
                        pattern, ownerUid, catalogAssetName, $selectCollection
                    FROM clothing_items
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE clothing_items")
                db.execSQL("ALTER TABLE clothing_items_new RENAME TO clothing_items")
            }
        }

        /**
         * Repairs version-22 databases created before activityTimeMinutes had its Room-required
         * database default. SQLite cannot alter a column default in place, so rebuild the table
         * while explicitly copying every stored value (including ids and nullable columns).
         */
        private fun repairWeeklySchedulesActivityTimeDefault(db: SupportSQLiteDatabase) {
            if (getColumnDefaultValue(db, "weekly_schedules", "activityTimeMinutes") == "540") return

            db.execSQL(
                """
                CREATE TABLE weekly_schedules_new (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    dayOfWeek TEXT NOT NULL,
                    dateDay INTEGER NOT NULL,
                    title TEXT NOT NULL,
                    weatherForecast TEXT NOT NULL,
                    formalityBadge TEXT NOT NULL,
                    outfitTitle TEXT NOT NULL,
                    outfitSubtitle TEXT NOT NULL,
                    outfitImageRes INTEGER,
                    isToday INTEGER NOT NULL,
                    isWorn INTEGER NOT NULL,
                    isUnscheduled INTEGER NOT NULL,
                    dateIso TEXT NOT NULL,
                    outfitId INTEGER,
                    occasion TEXT NOT NULL,
                    reminderEnabled INTEGER NOT NULL,
                    reminderTimeMinutes INTEGER NOT NULL,
                    activityTimeMinutes INTEGER NOT NULL DEFAULT 540,
                    notes TEXT NOT NULL,
                    wornAtEpochMillis INTEGER,
                    ownerUid TEXT NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO weekly_schedules_new (
                    id, dayOfWeek, dateDay, title, weatherForecast, formalityBadge,
                    outfitTitle, outfitSubtitle, outfitImageRes, isToday, isWorn,
                    isUnscheduled, dateIso, outfitId, occasion, reminderEnabled,
                    reminderTimeMinutes, activityTimeMinutes, notes, wornAtEpochMillis, ownerUid
                )
                SELECT
                    id, dayOfWeek, dateDay, title, weatherForecast, formalityBadge,
                    outfitTitle, outfitSubtitle, outfitImageRes, isToday, isWorn,
                    isUnscheduled, dateIso, outfitId, occasion, reminderEnabled,
                    reminderTimeMinutes, activityTimeMinutes, notes, wornAtEpochMillis, ownerUid
                FROM weekly_schedules
                """.trimIndent()
            )
            db.execSQL("DROP TABLE weekly_schedules")
            db.execSQL("ALTER TABLE weekly_schedules_new RENAME TO weekly_schedules")
        }

        private fun repairShoppingItemsDefaults(db: SupportSQLiteDatabase) {
            if (getColumnDefaultValue(db, "shopping_items", "quantity") == "1") return

            db.execSQL(
                """
                CREATE TABLE shopping_items_new (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    remoteId TEXT,
                    ownerUid TEXT NOT NULL,
                    name TEXT NOT NULL,
                    category TEXT NOT NULL,
                    estimatedPrice REAL NOT NULL,
                    currency TEXT NOT NULL,
                    shoppingUrl TEXT NOT NULL,
                    reason TEXT NOT NULL,
                    priority TEXT NOT NULL,
                    status TEXT NOT NULL,
                    favorite INTEGER NOT NULL,
                    quantity INTEGER NOT NULL DEFAULT 1,
                    actualPrice REAL,
                    purchasedAt INTEGER,
                    isDeleted INTEGER NOT NULL DEFAULT 0,
                    createdAt INTEGER NOT NULL,
                    updatedAt INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO shopping_items_new (
                    id, remoteId, ownerUid, name, category, estimatedPrice, currency,
                    shoppingUrl, reason, priority, status, favorite, quantity,
                    actualPrice, purchasedAt, isDeleted, createdAt, updatedAt
                )
                SELECT
                    id, remoteId, ownerUid, name, category, estimatedPrice, currency,
                    shoppingUrl, reason, priority, status, favorite,
                    COALESCE(quantity, 1), actualPrice, purchasedAt,
                    COALESCE(isDeleted, 0), createdAt, updatedAt
                FROM shopping_items
                """.trimIndent()
            )
            db.execSQL("DROP TABLE shopping_items")
            db.execSQL("ALTER TABLE shopping_items_new RENAME TO shopping_items")
        }

        /**
         * Repairs version-21 databases created by either branch. Each operation checks the live
         * schema first, so databases that already contain a field are left unchanged.
         */
        private val MIGRATION_21_22 = object : Migration(21, 22) {
            override fun migrate(db: SupportSQLiteDatabase) {
                repairClothingItemsCollection(db)
                repairShoppingItemsDefaults(db)
                if (!hasProfileColumn(db, "recommendedColorHexes")) {
                    db.execSQL("ALTER TABLE user_profiles ADD COLUMN recommendedColorHexes TEXT NOT NULL DEFAULT ''")
                }
                if (!hasProfileColumn(db, "colorsToAvoidHexes")) {
                    db.execSQL("ALTER TABLE user_profiles ADD COLUMN colorsToAvoidHexes TEXT NOT NULL DEFAULT ''")
                }
            }
        }

        private val MIGRATION_22_23 = object : Migration(22, 23) {
            override fun migrate(db: SupportSQLiteDatabase) {
                repairClothingItemsCollection(db)
                repairWeeklySchedulesActivityTimeDefault(db)
                repairShoppingItemsDefaults(db)
                if (!hasProfileColumn(db, "recommendedColorHexes")) {
                    db.execSQL("ALTER TABLE user_profiles ADD COLUMN recommendedColorHexes TEXT NOT NULL DEFAULT ''")
                }
                if (!hasProfileColumn(db, "colorsToAvoidHexes")) {
                    db.execSQL("ALTER TABLE user_profiles ADD COLUMN colorsToAvoidHexes TEXT NOT NULL DEFAULT ''")
                }
            }
        }

        private val MIGRATION_23_24 = object : Migration(23, 24) {
            override fun migrate(db: SupportSQLiteDatabase) {
                repairClothingItemsCollection(db)
                repairWeeklySchedulesActivityTimeDefault(db)
                repairShoppingItemsDefaults(db)
                if (!hasProfileColumn(db, "recommendedColorHexes")) {
                    db.execSQL("ALTER TABLE user_profiles ADD COLUMN recommendedColorHexes TEXT NOT NULL DEFAULT ''")
                }
                if (!hasProfileColumn(db, "colorsToAvoidHexes")) {
                    db.execSQL("ALTER TABLE user_profiles ADD COLUMN colorsToAvoidHexes TEXT NOT NULL DEFAULT ''")
                }
            }
        }

        internal val ALL_MIGRATIONS: Array<Migration> = arrayOf(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5,
            MIGRATION_5_6,
            MIGRATION_6_7,
            MIGRATION_7_8,
            MIGRATION_8_9,
            MIGRATION_9_10,
            MIGRATION_10_11,
            MIGRATION_11_12,
            MIGRATION_12_13,
            MIGRATION_13_14,
            MIGRATION_14_15,
            MIGRATION_15_16,
            MIGRATION_16_17,
            MIGRATION_17_18,
            MIGRATION_18_19,
            MIGRATION_19_20,
            MIGRATION_20_21,
            MIGRATION_21_22,
            MIGRATION_22_23,
            MIGRATION_23_24
        )

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "wearwise_db"
                )
                    .addMigrations(*ALL_MIGRATIONS)
                    .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
