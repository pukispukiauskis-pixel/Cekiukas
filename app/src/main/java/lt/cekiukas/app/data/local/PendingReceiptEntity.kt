package lt.cekiukas.app.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "pending_receipts")
data class PendingReceiptEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val filePath: String,
    val mimeType: String,
    val createdAt: Long = System.currentTimeMillis(),
    val status: String = STATUS_PENDING,
    val errorMessage: String? = null
) {
    companion object {
        const val STATUS_PENDING = "PENDING"
        const val STATUS_FAILED = "FAILED"
    }
}

@Dao
interface PendingReceiptDao {
    @Query("SELECT * FROM pending_receipts ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<PendingReceiptEntity>>

    @Query("SELECT * FROM pending_receipts ORDER BY createdAt ASC")
    suspend fun getAll(): List<PendingReceiptEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: PendingReceiptEntity): Long

    @Query("UPDATE pending_receipts SET status = :status, errorMessage = :errorMessage WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String, errorMessage: String?)

    @Query("DELETE FROM pending_receipts WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM pending_receipts")
    suspend fun deleteAll()
}
