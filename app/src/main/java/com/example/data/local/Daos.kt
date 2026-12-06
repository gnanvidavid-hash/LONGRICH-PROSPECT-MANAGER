package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MemberDao {
  @Query("SELECT * FROM members ORDER BY registrationDate DESC, id DESC")
  fun observeAll(): Flow<List<MemberEntity>>

  @Query("SELECT * FROM members ORDER BY registrationDate DESC, id DESC")
  suspend fun getAllOnce(): List<MemberEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entity: MemberEntity): Long

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAll(entities: List<MemberEntity>)

  @Query("SELECT * FROM members WHERE id = :id LIMIT 1")
  suspend fun getById(id: Long): MemberEntity?

  @Query("DELETE FROM members WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("DELETE FROM members")
  suspend fun deleteAll()
}

@Dao
interface ClientDao {
  @Query("SELECT * FROM clients ORDER BY createdAt DESC, id DESC")
  fun observeAll(): Flow<List<ClientEntity>>

  @Query("SELECT * FROM clients ORDER BY createdAt DESC, id DESC")
  suspend fun getAllOnce(): List<ClientEntity>

  @Query("SELECT * FROM clients WHERE memberId = :memberId LIMIT 1")
  suspend fun getByMemberId(memberId: Long): ClientEntity?

  @Query("SELECT * FROM clients WHERE LOWER(name) = LOWER(:name) LIMIT 1")
  suspend fun getByName(name: String): ClientEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entity: ClientEntity): Long

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAll(entities: List<ClientEntity>)

  @Query("DELETE FROM clients WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("DELETE FROM clients")
  suspend fun deleteAll()
}

@Dao
interface ProductDao {
  @Query("SELECT * FROM products ORDER BY name ASC")
  fun observeAll(): Flow<List<ProductEntity>>

  @Query("SELECT * FROM products ORDER BY name ASC")
  suspend fun getAllOnce(): List<ProductEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entity: ProductEntity): Long

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAll(entities: List<ProductEntity>)

  @Query("DELETE FROM products WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("DELETE FROM products")
  suspend fun deleteAll()
}

@Dao
interface SaleDao {
  @Query("SELECT * FROM sales ORDER BY saleDate DESC, id DESC")
  fun observeAll(): Flow<List<SaleEntity>>

  @Query("SELECT * FROM sales ORDER BY saleDate DESC, id DESC")
  suspend fun getAllOnce(): List<SaleEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entity: SaleEntity): Long

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAll(entities: List<SaleEntity>)

  @Query("SELECT * FROM sales WHERE id = :id LIMIT 1")
  suspend fun getById(id: Long): SaleEntity?

  @Query("DELETE FROM sales WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("DELETE FROM sales")
  suspend fun deleteAll()
}

@Dao
interface WithdrawalDao {
  @Query("SELECT * FROM withdrawals ORDER BY requestDate DESC, id DESC")
  fun observeAll(): Flow<List<WithdrawalEntity>>

  @Query("SELECT * FROM withdrawals ORDER BY requestDate DESC, id DESC")
  suspend fun getAllOnce(): List<WithdrawalEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entity: WithdrawalEntity): Long

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAll(entities: List<WithdrawalEntity>)

  @Query("DELETE FROM withdrawals WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("DELETE FROM withdrawals")
  suspend fun deleteAll()
}

@Dao
interface FollowUpDao {
  @Query("SELECT * FROM follow_ups ORDER BY isDone ASC, dueDate ASC, id DESC")
  fun observeAll(): Flow<List<FollowUpEntity>>

  @Query("SELECT * FROM follow_ups ORDER BY dueDate ASC, id DESC")
  suspend fun getAllOnce(): List<FollowUpEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entity: FollowUpEntity): Long

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAll(entities: List<FollowUpEntity>)

  @Query("DELETE FROM follow_ups WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("DELETE FROM follow_ups")
  suspend fun deleteAll()
}

@Dao
interface MemberInteractionDao {
  @Query("SELECT * FROM member_interactions ORDER BY timestamp DESC, id DESC")
  fun observeAll(): Flow<List<MemberInteractionEntity>>

  @Query("SELECT * FROM member_interactions ORDER BY timestamp DESC, id DESC")
  suspend fun getAllOnce(): List<MemberInteractionEntity>

  @Query("SELECT * FROM member_interactions WHERE memberId = :memberId ORDER BY timestamp DESC, id DESC")
  suspend fun getForMemberOnce(memberId: Long): List<MemberInteractionEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(entity: MemberInteractionEntity): Long

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAll(entities: List<MemberInteractionEntity>)

  @Query("UPDATE member_interactions SET memberId = :targetMemberId WHERE memberId = :oldMemberId")
  suspend fun reassignMember(oldMemberId: Long, targetMemberId: Long)

  @Query("DELETE FROM member_interactions WHERE memberId = :memberId")
  suspend fun deleteForMember(memberId: Long)

  @Query("DELETE FROM member_interactions WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("DELETE FROM member_interactions")
  suspend fun deleteAll()
}

@Dao
interface ActivityLogDao {
  @Query("SELECT * FROM activity_logs ORDER BY timestamp DESC, id DESC LIMIT 200")
  fun observeRecent(): Flow<List<ActivityLogEntity>>

  @Query("SELECT * FROM activity_logs ORDER BY timestamp DESC, id DESC")
  suspend fun getAllOnce(): List<ActivityLogEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(entity: ActivityLogEntity): Long

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAll(entities: List<ActivityLogEntity>)

  @Query("DELETE FROM activity_logs")
  suspend fun deleteAll()
}
