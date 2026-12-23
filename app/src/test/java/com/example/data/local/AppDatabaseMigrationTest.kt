package com.example.data.local

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.entity.ClothingItemEntity
import com.example.data.local.entity.ShoppingItemEntity
import com.example.data.local.entity.UserProfileEntity
import com.example.data.local.entity.WeeklyScheduleEntity
import com.example.data.local.entity.TripEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppDatabaseMigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `version 16 to 23 preserves personal color data and migrates later fields`() = runBlocking {
        val name = "migration_16_to_23.db"
        try {
            createCurrentDatabase(name).withDatabase { database ->
                seedRepresentativeRows(database)
            }
            prepareVersion16Fixture(name)

            createCurrentDatabase(name).withDatabase { database ->
                val sqlite = database.openHelper.writableDatabase
                assertEquals(23, userVersion(sqlite))

                val profile = database.userProfileDao().getUserProfileOnce(ownerUid = "", id = 1L)
                assertEquals("Amina", profile?.firstName)
                assertEquals("Soft Summer", profile?.colorSeason)
                assertEquals(listOf("#123456", "#ABCDEF").joinToString(","), profile?.recommendedColorHexes)
                assertEquals("#654321", profile?.colorsToAvoidHexes)

                val clothing = database.clothingItemDao().getAllClothingItemsSnapshot().single()
                assertEquals("Men", clothing.collection)

                val shoppingItem = database.shoppingItemDao().snapshot().single()
                assertEquals(1, shoppingItem.quantity)
                assertNull(shoppingItem.actualPrice)
                assertNull(shoppingItem.purchasedAt)
                assertFalse(shoppingItem.isDeleted)

                val schedule = database.weeklyScheduleDao().getWeeklySchedule().first().single()
                assertEquals(540, schedule.activityTimeMinutes)

                assertEquals(1, scalarInt(sqlite, "SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' AND name = 'shopping_budgets'"))
                assertCompositePrimaryKey(sqlite, "user_profiles", listOf("id", "ownerUid"))
                assertCompositePrimaryKey(sqlite, "outfit_items", listOf("outfitId", "clothingId"))
                assertEquals(
                    1,
                    scalarInt(sqlite, "SELECT COUNT(*) FROM sqlite_master WHERE type = 'index' AND name = 'index_outfit_feedback_ownerUid_outfitId'")
                )
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    @Test
    fun `version 21 to 23 adds merged columns and preserves defaults`() = runBlocking {
        val name = "migration_21_to_23.db"
        try {
            createCurrentDatabase(name).withDatabase { database ->
                seedRepresentativeRows(database)
            }
            prepareVersion21FixtureMissingMergedColumns(name)

            createCurrentDatabase(name).withDatabase { database ->
                val sqlite = database.openHelper.writableDatabase
                assertEquals(23, userVersion(sqlite))
                val profile = database.userProfileDao().getUserProfileOnce(ownerUid = "", id = 1L)
                assertEquals("Amina", profile?.firstName)
                assertEquals("", profile?.recommendedColorHexes)
                assertEquals("", profile?.colorsToAvoidHexes)
                assertEquals("Men", database.clothingItemDao().getAllClothingItemsSnapshot().single().collection)
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    @Test
    fun `version 22 to 23 preserves schedule values and sets the Room default`() = runBlocking {
        val name = "migration_22_to_23.db"
        try {
            createCurrentDatabase(name).withDatabase { database ->
                seedRepresentativeRows(database)
            }
            prepareVersion22FixtureWithoutRoomDefaults(name)

            createCurrentDatabase(name).withDatabase { database ->
                val sqlite = database.openHelper.writableDatabase
                assertEquals(23, userVersion(sqlite))
                val schedule = database.weeklyScheduleDao().getWeeklySchedule().first().single()
                assertEquals(600, schedule.activityTimeMinutes)
                assertEquals("540", columnDefault(sqlite, "weekly_schedules", "activityTimeMinutes"))

                val shoppingItem = database.shoppingItemDao().snapshot().single()
                assertEquals(3, shoppingItem.quantity)
                assertEquals(19.50, shoppingItem.actualPrice ?: 0.0, 0.0)
                assertEquals(150L, shoppingItem.purchasedAt)
                assertFalse(shoppingItem.isDeleted)
                assertEquals("1", columnDefault(sqlite, "shopping_items", "quantity"))
                assertEquals("0", columnDefault(sqlite, "shopping_items", "isDeleted"))

                val trip = database.tripDao().observeAll().first().single()
                assertEquals("Nairobi", trip.destination)
                assertEquals(-1.28, trip.destinationLat ?: 0.0, 0.0)
                assertEquals(36.82, trip.destinationLng ?: 0.0, 0.0)
                assertEquals("Train", trip.transportMode)
                assertEquals("''", columnDefault(sqlite, "trips", "ownerUid"))
                assertEquals("NULL", columnDefault(sqlite, "trips", "destinationLat"))
                assertEquals("'Car'", columnDefault(sqlite, "trips", "transportMode"))
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    private fun createCurrentDatabase(name: String): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, name)
            .allowMainThreadQueries()
            .addMigrations(*AppDatabase.ALL_MIGRATIONS)
            .build()
            .also { it.openHelper.writableDatabase }

    private suspend fun <T> AppDatabase.withDatabase(block: suspend (AppDatabase) -> T): T =
        try {
            block(this)
        } finally {
            close()
        }

    private suspend fun seedRepresentativeRows(database: AppDatabase) {
        database.userProfileDao().insertOrUpdateProfile(
            UserProfileEntity(
                ownerUid = "",
                firstName = "Amina",
                nickname = "A",
                email = "amina@example.invalid",
                ageRange = "30-39",
                gender = "",
                country = "Kenya",
                region = "Nairobi",
                profession = "Researcher",
                dressEnvironment = "Office",
                stylePreferences = "Smart Casual",
                favoriteColors = "Navy",
                avoidedColors = "Neon",
                commonOccasions = "Work",
                climate = "Temperate",
                silhouetteArchetype = "",
                profileImage = null,
                profileImageRes = null,
                colorSeason = "Soft Summer",
                skinUndertone = "Cool",
                hairColorAnalyzed = "Dark brown",
                eyeColorAnalyzed = "Brown",
                recommendedColors = "Navy,Plum",
                recommendedColorHexes = "#123456,#ABCDEF",
                colorsToAvoid = "Orange",
                colorsToAvoidHexes = "#654321",
                colorAnalysisRationale = "Test rationale",
                colorAnalysisPhotoPath = "color-analysis.jpg",
                createdAt = 100L,
                updatedAt = 200L
            )
        )
        database.clothingItemDao().insertClothingItem(
            ClothingItemEntity(
                name = "Oxford shirt",
                category = "Tops",
                color = "Navy",
                style = "Smart Casual",
                season = "All-Season",
                formality = "Smart Casual",
                formalityScore = 6,
                fabric = "Cotton",
                isFavorite = false,
                imageRes = null,
                imageUri = null,
                wearCount = 0,
                lastWornDate = null,
                createdAt = 100L,
                collection = "Women"
            )
        )
        database.shoppingItemDao().insert(
            ShoppingItemEntity(
                name = "Loafers",
                category = "Shoes",
                quantity = 3,
                actualPrice = 19.50,
                purchasedAt = 150L,
                createdAt = 100L,
                updatedAt = 200L
            )
        )
        database.weeklyScheduleDao().insertSchedule(
            WeeklyScheduleEntity(
                dayOfWeek = "Monday",
                dateDay = 1,
                title = "Work",
                weatherForecast = "Clear",
                formalityBadge = "Business casual",
                outfitTitle = "Office outfit",
                outfitSubtitle = "Navy and neutral",
                outfitImageRes = null,
                isToday = false,
                isWorn = false,
                isUnscheduled = false,
                dateIso = "2026-12-21",
                activityTimeMinutes = 600
            )
        )
        database.tripDao().insert(
            TripEntity(
                destination = "Nairobi",
                departureDate = "2026-12-22",
                returnDate = "2026-12-24",
                weatherPreference = "Mild",
                occasion = "Work",
                packingListJson = "[]",
                itineraryJson = "{}",
                createdAt = 300L,
                destinationLat = -1.28,
                destinationLng = 36.82,
                transportMode = "Train"
            )
        )
    }

    private fun prepareVersion16Fixture(name: String) {
        context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { database ->
            database.execSQL("ALTER TABLE weekly_schedules DROP COLUMN activityTimeMinutes")
            database.execSQL("ALTER TABLE shopping_items DROP COLUMN quantity")
            database.execSQL("ALTER TABLE shopping_items DROP COLUMN actualPrice")
            database.execSQL("ALTER TABLE shopping_items DROP COLUMN purchasedAt")
            database.execSQL("ALTER TABLE shopping_items DROP COLUMN isDeleted")
            database.execSQL("DROP TABLE shopping_budgets")
            database.execSQL("ALTER TABLE clothing_items DROP COLUMN collection")
            rebuildProfileAsVersion16(database)
            database.version = 16
        }
    }

    private fun prepareVersion21FixtureMissingMergedColumns(name: String) {
        context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { database ->
            database.execSQL("ALTER TABLE user_profiles DROP COLUMN recommendedColorHexes")
            database.execSQL("ALTER TABLE user_profiles DROP COLUMN colorsToAvoidHexes")
            database.execSQL("ALTER TABLE clothing_items DROP COLUMN collection")
            database.version = 21
        }
    }

    private fun prepareVersion22FixtureWithoutRoomDefaults(name: String) {
        context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { database ->
            database.execSQL(
                """
                CREATE TABLE weekly_schedules_v22 (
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
                    activityTimeMinutes INTEGER NOT NULL,
                    notes TEXT NOT NULL,
                    wornAtEpochMillis INTEGER,
                    ownerUid TEXT NOT NULL
                )
                """.trimIndent()
            )
            val columns = "id, dayOfWeek, dateDay, title, weatherForecast, formalityBadge, " +
                "outfitTitle, outfitSubtitle, outfitImageRes, isToday, isWorn, isUnscheduled, " +
                "dateIso, outfitId, occasion, reminderEnabled, reminderTimeMinutes, " +
                "activityTimeMinutes, notes, wornAtEpochMillis, ownerUid"
            database.execSQL(
                "INSERT INTO weekly_schedules_v22 ($columns) SELECT $columns FROM weekly_schedules"
            )
            database.execSQL("DROP TABLE weekly_schedules")
            database.execSQL("ALTER TABLE weekly_schedules_v22 RENAME TO weekly_schedules")

            database.execSQL(
                """
                CREATE TABLE shopping_items_v22 (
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
                    quantity INTEGER NOT NULL,
                    actualPrice REAL,
                    purchasedAt INTEGER,
                    isDeleted INTEGER NOT NULL,
                    createdAt INTEGER NOT NULL,
                    updatedAt INTEGER NOT NULL
                )
                """.trimIndent()
            )
            val shoppingColumns = "id, remoteId, ownerUid, name, category, estimatedPrice, currency, " +
                "shoppingUrl, reason, priority, status, favorite, quantity, actualPrice, purchasedAt, " +
                "isDeleted, createdAt, updatedAt"
            database.execSQL(
                "INSERT INTO shopping_items_v22 ($shoppingColumns) SELECT $shoppingColumns FROM shopping_items"
            )
            database.execSQL("DROP TABLE shopping_items")
            database.execSQL("ALTER TABLE shopping_items_v22 RENAME TO shopping_items")

            database.execSQL(
                """
                CREATE TABLE trips_v22 (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    destination TEXT NOT NULL,
                    departureDate TEXT NOT NULL,
                    returnDate TEXT NOT NULL,
                    weatherPreference TEXT NOT NULL,
                    occasion TEXT NOT NULL,
                    packingListJson TEXT NOT NULL,
                    itineraryJson TEXT NOT NULL,
                    ownerUid TEXT NOT NULL,
                    createdAt INTEGER NOT NULL,
                    destinationLat REAL,
                    destinationLng REAL,
                    repackingAlert TEXT NOT NULL,
                    originLat REAL,
                    originLng REAL,
                    travelDistanceKm REAL,
                    travelDurationHours REAL,
                    transportMode TEXT NOT NULL
                )
                """.trimIndent()
            )
            val tripColumns = "id, destination, departureDate, returnDate, weatherPreference, occasion, " +
                "packingListJson, itineraryJson, ownerUid, createdAt, destinationLat, destinationLng, " +
                "repackingAlert, originLat, originLng, travelDistanceKm, travelDurationHours, transportMode"
            database.execSQL("INSERT INTO trips_v22 ($tripColumns) SELECT $tripColumns FROM trips")
            database.execSQL("DROP TABLE trips")
            database.execSQL("ALTER TABLE trips_v22 RENAME TO trips")
            database.version = 22
        }
    }

    private fun rebuildProfileAsVersion16(database: android.database.sqlite.SQLiteDatabase) {
        database.execSQL(
            """
            CREATE TABLE user_profiles_v16 (
                id INTEGER NOT NULL PRIMARY KEY,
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
                updatedAt INTEGER NOT NULL
            )
            """.trimIndent()
        )
        val columns = listOf(
            "id", "firstName", "nickname", "email", "ageRange", "gender", "country", "region",
            "profession", "dressEnvironment", "stylePreferences", "favoriteColors", "avoidedColors",
            "commonOccasions", "climate", "silhouetteArchetype", "profileImage", "profileImageRes",
            "colorSeason", "skinUndertone", "hairColorAnalyzed", "eyeColorAnalyzed", "recommendedColors",
            "recommendedColorHexes", "colorsToAvoid", "colorsToAvoidHexes", "colorAnalysisRationale",
            "colorAnalysisPhotoPath", "createdAt", "updatedAt"
        ).joinToString(", ")
        database.execSQL("INSERT INTO user_profiles_v16 ($columns) SELECT $columns FROM user_profiles")
        database.execSQL("DROP TABLE user_profiles")
        database.execSQL("ALTER TABLE user_profiles_v16 RENAME TO user_profiles")
    }

    private fun userVersion(database: SupportSQLiteDatabase): Int =
        database.query("PRAGMA user_version").use { cursor ->
            check(cursor.moveToFirst())
            cursor.getInt(0)
        }

    private fun scalarInt(database: SupportSQLiteDatabase, query: String): Int =
        database.query(query).use { cursor ->
            check(cursor.moveToFirst())
            cursor.getInt(0)
        }

    private fun columnDefault(database: SupportSQLiteDatabase, table: String, column: String): String? =
        database.query("PRAGMA table_info(`$table`)").use { cursor ->
            val nameIndex = cursor.getColumnIndexOrThrow("name")
            val defaultIndex = cursor.getColumnIndexOrThrow("dflt_value")
            var value: String? = null
            while (cursor.moveToNext()) {
                if (cursor.getString(nameIndex) == column) {
                    value = if (cursor.isNull(defaultIndex)) null else cursor.getString(defaultIndex)
                    break
                }
            }
            value
        }

    private fun assertCompositePrimaryKey(database: SupportSQLiteDatabase, table: String, expected: List<String>) {
        val actual = mutableListOf<Pair<Int, String>>()
        database.query("PRAGMA table_info(`$table`)").use { cursor ->
            val nameIndex = cursor.getColumnIndexOrThrow("name")
            val primaryKeyIndex = cursor.getColumnIndexOrThrow("pk")
            while (cursor.moveToNext()) {
                val position = cursor.getInt(primaryKeyIndex)
                if (position > 0) actual += position to cursor.getString(nameIndex)
            }
        }
        assertEquals(expected, actual.sortedBy { it.first }.map { it.second })
    }
}
