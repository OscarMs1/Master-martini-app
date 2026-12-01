package cl.duoc.mastermartini.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [UserEntity::class, QuoteItemEntity::class, QuoteEntity::class, ReservationEntity::class],
    version = 3,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun quoteDao(): QuoteDao
    abstract fun reservationDao(): ReservationDao

    companion object {
        /** Columna nueva y anulable: conserva usuarios, carrito, pedidos y reservas antiguas. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE quotes ADD COLUMN orderStatus TEXT")
            }
        }

        @Volatile private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "master_martini.db",
            )
                // 2 → 3 agrega el estado de seguimiento de los pedidos sin borrar nada.
                .addMigrations(MIGRATION_2_3)
                // Desde la versión 1 se recrea la BD: en la versión 2 las cuentas pasaron al
                // backend, así que las cuentas locales antiguas ya no sirven.
                .fallbackToDestructiveMigration()
                .build()
                .also { instance = it }
        }
    }
}
