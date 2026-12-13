package lt.cekiukas.app.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "categories",
    indices = [Index(value = ["parentId"])]
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val iconKey: String,
    val colorHex: Long,
    val parentId: Long? = null,
    val monthlyLimit: Double? = null,
    val isSystem: Boolean = false
)

data class CategoryNode(
    val category: CategoryEntity,
    val subcategories: List<CategoryEntity>
)

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY parentId IS NOT NULL ASC, isSystem DESC, id ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY parentId IS NOT NULL ASC, isSystem DESC, id ASC")
    suspend fun getAll(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getById(id: Long): CategoryEntity?

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun countAll(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(category: CategoryEntity): Long

    @Update
    suspend fun update(category: CategoryEntity)

    @Query("UPDATE categories SET monthlyLimit = :limit WHERE id = :categoryId")
    suspend fun updateMonthlyLimit(categoryId: Long, limit: Double?)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM categories WHERE parentId = :parentId")
    suspend fun deleteByParentId(parentId: Long)

    @Query("DELETE FROM categories")
    suspend fun deleteAll()
}
