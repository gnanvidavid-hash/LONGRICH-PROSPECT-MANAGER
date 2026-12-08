package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities =
    [
      MemberEntity::class,
      ClientEntity::class,
      MemberInteractionEntity::class,
      ProductEntity::class,
      SaleEntity::class,
      WithdrawalEntity::class,
      FollowUpEntity::class,
      ActivityLogEntity::class,
    ],
  version = 4,
  exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
  abstract fun memberDao(): MemberDao
  abstract fun clientDao(): ClientDao
  abstract fun memberInteractionDao(): MemberInteractionDao
  abstract fun productDao(): ProductDao
  abstract fun saleDao(): SaleDao
  abstract fun withdrawalDao(): WithdrawalDao
  abstract fun followUpDao(): FollowUpDao
  abstract fun activityLogDao(): ActivityLogDao

  companion object {
    @Volatile private var instance: AppDatabase? = null

    private val MIGRATION_1_2 =
      object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            "ALTER TABLE members ADD COLUMN interestType TEXT NOT NULL DEFAULT 'PRODUITS'"
          )
          db.execSQL(
            "ALTER TABLE members ADD COLUMN lastActivityAt INTEGER NOT NULL DEFAULT 0"
          )
          db.execSQL("UPDATE members SET lastActivityAt = registrationDate WHERE lastActivityAt = 0")
          db.execSQL(
            "ALTER TABLE sales ADD COLUMN deliveryStatus TEXT NOT NULL DEFAULT 'EN_PREPARATION'"
          )
          db.execSQL("ALTER TABLE sales ADD COLUMN deliveredAt INTEGER")
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `clients` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `memberId` INTEGER,
              `name` TEXT NOT NULL,
              `whatsappPhone` TEXT NOT NULL,
              `country` TEXT NOT NULL,
              `interestType` TEXT NOT NULL,
              `createdAt` INTEGER NOT NULL,
              `totalOrders` INTEGER NOT NULL,
              `totalSpent` INTEGER NOT NULL,
              `notes` TEXT NOT NULL
            )
            """.trimIndent()
          )
        }
      }

    private val MIGRATION_2_3 =
      object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `member_interactions` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `memberId` INTEGER NOT NULL,
              `timestamp` INTEGER NOT NULL,
              `channel` TEXT NOT NULL,
              `summary` TEXT NOT NULL
            )
            """.trimIndent()
          )
        }
      }

    internal val MIGRATION_3_4 =
      object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            "ALTER TABLE members ADD COLUMN businessSystem TEXT NOT NULL DEFAULT ''"
          )
        }
      }

    fun getInstance(context: Context): AppDatabase =
      instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "longrich_pro.db",
              )
              .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
              .build()
              .also { instance = it }
        }
  }
}
