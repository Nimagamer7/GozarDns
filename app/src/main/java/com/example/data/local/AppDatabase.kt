package com.example.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.DiagnosticReport
import com.example.data.model.DnsServer
import com.example.data.model.SubscriptionSource
import com.example.data.model.TunnelProfile
import kotlinx.coroutines.flow.Flow

@Dao
interface DnsDao {
    @Query("SELECT * FROM dns_servers ORDER BY isCustom ASC, CASE WHEN isReachable = 1 THEN 0 WHEN isReachable IS NULL THEN 1 ELSE 2 END, COALESCE(lastLatencyMs, 999999) ASC, id ASC")
    fun observeAll(): Flow<List<DnsServer>>

    @Query("SELECT COUNT(*) FROM dns_servers")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(servers: List<DnsServer>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(server: DnsServer): Long

    @Update
    suspend fun update(server: DnsServer)

    @Delete
    suspend fun delete(server: DnsServer)

    @Query("UPDATE dns_servers SET lastLatencyMs = :latencyMs, isReachable = :reachable, lastTestedAt = :testedAt WHERE id = :id")
    suspend fun updateBenchmark(id: Long, latencyMs: Long?, reachable: Boolean, testedAt: Long)
}

@Dao
interface TunnelDao {
    @Query("SELECT * FROM tunnel_profiles ORDER BY id DESC")
    fun observeAll(): Flow<List<TunnelProfile>>

    @Query("SELECT * FROM tunnel_profiles WHERE domain = :domain AND publicKeyHex = :publicKeyHex LIMIT 1")
    suspend fun findByIdentity(domain: String, publicKeyHex: String): TunnelProfile?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(profile: TunnelProfile): Long

    @Update
    suspend fun update(profile: TunnelProfile)

    @Delete
    suspend fun delete(profile: TunnelProfile)

    @Query("UPDATE tunnel_profiles SET lastCheckOk = :ok, lastCheckNote = :note, lastCheckedAt = :checkedAt WHERE id = :id")
    suspend fun updateCheckResult(id: Long, ok: Boolean, note: String, checkedAt: Long)

    @Query("UPDATE tunnel_profiles SET resolverEndpoint = :endpoint, transport = :transport WHERE id = :id")
    suspend fun updateResolver(id: Long, endpoint: String, transport: String)
}

@Dao
interface SubscriptionDao {
    @Query("SELECT * FROM subscription_sources ORDER BY id DESC")
    fun observeAll(): Flow<List<SubscriptionSource>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(source: SubscriptionSource): Long

    @Delete
    suspend fun delete(source: SubscriptionSource)

    @Query("UPDATE subscription_sources SET lastSyncedAt = :syncedAt, lastProfileCount = :count, lastSyncOk = :ok, lastError = :error WHERE id = :id")
    suspend fun updateSyncResult(id: Long, syncedAt: Long, count: Int, ok: Boolean, error: String)
}

@Dao
interface DiagnosticDao {
    @Query("SELECT * FROM diagnostic_reports ORDER BY timestamp DESC LIMIT 15")
    fun observeRecent(): Flow<List<DiagnosticReport>>

    @Insert
    suspend fun insert(report: DiagnosticReport): Long

    @Query("DELETE FROM diagnostic_reports")
    suspend fun clearAll()
}

@Database(
    entities = [DnsServer::class, TunnelProfile::class, DiagnosticReport::class, SubscriptionSource::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dnsDao(): DnsDao
    abstract fun tunnelDao(): TunnelDao
    abstract fun subscriptionDao(): SubscriptionDao
    abstract fun diagnosticDao(): DiagnosticDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS subscription_sources (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        url TEXT NOT NULL,
                        lastSyncedAt INTEGER,
                        lastProfileCount INTEGER NOT NULL,
                        lastSyncOk INTEGER,
                        lastError TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }
    }
}
