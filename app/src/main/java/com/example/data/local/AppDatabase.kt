package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities =
    [
      MemberEntity::class,
      ProductEntity::class,
      SaleEntity::class,
      WithdrawalEntity::class,
      FollowUpEntity::class,
      ActivityLogEntity::class,
    ],
  version = 1,
  exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
  abstract fun memberDao(): MemberDao
  abstract fun productDao(): ProductDao
  abstract fun saleDao(): SaleDao
  abstract fun withdrawalDao(): WithdrawalDao
  abstract fun followUpDao(): FollowUpDao
  abstract fun activityLogDao(): ActivityLogDao

  companion object {
    @Volatile private var instance: AppDatabase? = null

    fun getInstance(context: Context): AppDatabase =
      instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "longrich_pro.db",
              )
              .build()
              .also { instance = it }
        }
  }
}
