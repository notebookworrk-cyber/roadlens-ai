package ai.roadlens.data.session

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/**
 * One analysis session (a Live run or a Video Lab run). D8: local-only,
 * session-scoped, deletable. No plate text or location is stored here —
 * vehicle details arrive with Phase 05+.
 */
@Entity(tableName = "sessions")
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAtMillis: Long,
    val endedAtMillis: Long,
    val vehicleCount: Int,
    /** "live" or "video" */
    val source: String
)

@Dao
interface SessionDao {
    @Query("SELECT * FROM sessions ORDER BY startedAtMillis DESC")
    fun getAll(): Flow<List<SessionEntity>>

    @Query("SELECT COUNT(*) FROM sessions")
    fun count(): Flow<Int>

    @Query("SELECT COALESCE(SUM(vehicleCount), 0) FROM sessions")
    fun totalVehicles(): Flow<Long>

    @Insert
    suspend fun insert(session: SessionEntity): Long

    // DELETE @Query methods return the affected-row count (Int), not Unit:
    // Room 2.6.1's KSP processor crashed on suspend funs returning Unit
    // ("unexpected jvm signature V", CI run #9). Int is also the canonical
    // Room pattern for write queries.
    @Query("DELETE FROM sessions WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query("DELETE FROM sessions")
    suspend fun deleteAll(): Int

    @Query("DELETE FROM sessions WHERE endedAtMillis < :olderThanMillis")
    suspend fun deleteOlderThan(olderThanMillis: Long): Int
}

@Database(entities = [SessionEntity::class], version = 1, exportSchema = false)
abstract class RoadLensDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao
}

class SessionRepository(private val dao: SessionDao) {
    val allSessions: Flow<List<SessionEntity>> = dao.getAll()
    val sessionCount: Flow<Int> = dao.count()
    val totalVehicles: Flow<Long> = dao.totalVehicles()

    suspend fun insert(session: SessionEntity): Long = dao.insert(session)
    suspend fun deleteById(id: Long) = dao.deleteById(id)
    suspend fun deleteAll() = dao.deleteAll()
    suspend fun deleteOlderThan(olderThanMillis: Long) = dao.deleteOlderThan(olderThanMillis)
}
