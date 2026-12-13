package lt.cekiukas.app.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * Vartotojo asmeninio „Mano infliacija“ krepšelio prekė arba išlaida.
 */
@Entity(tableName = "inflation_items")
data class InflationItemEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val basePrice: Double,
    val currentPrice: Double,
    val monthlyQuantity: Double = 1.0,
    val updatedAt: Long = System.currentTimeMillis()
)

@Dao
interface InflationItemDao {
    @Query("SELECT * FROM inflation_items ORDER BY updatedAt DESC, id DESC")
    fun observeAll(): Flow<List<InflationItemEntity>>

    @Query("SELECT * FROM inflation_items ORDER BY updatedAt DESC, id DESC")
    suspend fun getAll(): List<InflationItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: InflationItemEntity): Long

    @Update
    suspend fun update(item: InflationItemEntity)

    @Query("DELETE FROM inflation_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM inflation_items")
    suspend fun deleteAll()
}
