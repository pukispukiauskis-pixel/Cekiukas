package lt.cekiukas.app.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "recurring_entries")
data class RecurringEntryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val amount: Double,
    val isIncome: Boolean,
    val dayOfMonth: Int,
    val category: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Dao
interface RecurringEntryDao {
    @Query("SELECT * FROM recurring_entries ORDER BY isIncome ASC, dayOfMonth ASC, title ASC")
    fun observeAll(): Flow<List<RecurringEntryEntity>>

    @Query("SELECT * FROM recurring_entries ORDER BY isIncome ASC, dayOfMonth ASC, title ASC")
    suspend fun getAll(): List<RecurringEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: RecurringEntryEntity): Long

    @Query("DELETE FROM recurring_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM recurring_entries")
    suspend fun deleteAll()
}

@Entity(tableName = "category_rules")
data class CategoryRuleEntity(
    @PrimaryKey
    val normalizedName: String,
    val originalName: String,
    val category: String,
    val subcategory: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Dao
interface CategoryRuleDao {
    @Query("SELECT * FROM category_rules ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<CategoryRuleEntity>>

    @Query("SELECT * FROM category_rules")
    suspend fun getAll(): List<CategoryRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: CategoryRuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rules: List<CategoryRuleEntity>)

    @Query("UPDATE category_rules SET category = :newName WHERE category = :oldName")
    suspend fun renameRuleCategory(oldName: String, newName: String)

    @Query("UPDATE category_rules SET category = :fallbackCategory, subcategory = :fallbackSubcategory WHERE category = :deletedCategory")
    suspend fun reassignRuleCategory(
        deletedCategory: String,
        fallbackCategory: String,
        fallbackSubcategory: String
    )

    @Query("DELETE FROM category_rules WHERE normalizedName = :normalizedName")
    suspend fun deleteByKey(normalizedName: String)

    @Query("DELETE FROM category_rules")
    suspend fun deleteAll()
}
