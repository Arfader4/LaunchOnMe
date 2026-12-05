package pl.rafal.pickonme

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "przejrzane_zdjecia")
data class PrzejrzaneZdjecieEntity(
    @PrimaryKey val mediaId: Long,
    val dataPrzejrzenia: Long = System.currentTimeMillis()
)

@Dao
interface PostepDao {
    @Query("SELECT mediaId FROM przejrzane_zdjecia")
    fun obserwujPrzejrzaneIds(): Flow<List<Long>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun oznaczJakoPrzejrzane(zdjecie: PrzejrzaneZdjecieEntity)

    @Query("DELETE FROM przejrzane_zdjecia WHERE mediaId = :mediaId")
    suspend fun usunZPrzejrzanych(mediaId: Long)

    @Query("DELETE FROM przejrzane_zdjecia")
    suspend fun wyczyscCalaHistorie()
}

@Database(entities = [PrzejrzaneZdjecieEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun postepDao(): PostepDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "pickonme.db"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
