package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        TripEntity::class,
        TripMemberEntity::class,
        DestinationEntity::class,
        RouteLegEntity::class,
        VehicleEntity::class,
        PassengerEntity::class,
        SavedPlaceEntity::class,
        AccommodationEntity::class,
        ItineraryItemEntity::class,
        ExpenseEntity::class,
        ExpenseParticipantEntity::class,
        SettlementEntity::class,
        ChecklistItemEntity::class,
        TravelJournalEntryEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class TripMateDatabase : RoomDatabase() {
    abstract fun dao(): TripMateDao

    companion object {
        @Volatile
        private var INSTANCE: TripMateDatabase? = null

        fun getInstance(context: Context): TripMateDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TripMateDatabase::class.java,
                    "tripmate_local.db"
                ).fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
