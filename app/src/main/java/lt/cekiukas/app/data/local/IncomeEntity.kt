package lt.cekiukas.app.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Pajamų įrašas (pvz., atlyginimas). Pridėta v2.0 per saugią Room migraciją 1 -> 2,
 * kuri tik sukuria naują lentelę ir neliečia esamų čekių.
 */
@Entity(tableName = "incomes")
data class IncomeEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val amount: Double,
    /** ISO date format YYYY-MM-DD */
    val dateIso: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Dao
interface IncomeDao {

    @Query("SELECT * FROM incomes ORDER BY dateIso DESC, createdAt DESC")
    fun observeAll(): Flow<List<IncomeEntity>>

    @Query("SELECT * FROM incomes ORDER BY dateIso DESC, createdAt DESC")
    suspend fun getAll(): List<IncomeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(income: IncomeEntity): Long

    @Query("DELETE FROM incomes WHERE id = :incomeId")
    suspend fun deleteById(incomeId: Long)

    @Query("DELETE FROM incomes")
    suspend fun deleteAll()
}
