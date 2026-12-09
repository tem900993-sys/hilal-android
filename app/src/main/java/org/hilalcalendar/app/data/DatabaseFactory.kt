package org.hilalcalendar.app.data

import android.content.Context
import androidx.room.Room
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

object DatabaseFactory {
    @Volatile private var instance: HilalDatabase? = null

    fun get(context: Context): HilalDatabase = instance ?: synchronized(this) {
        instance ?: run {
            System.loadLibrary("sqlcipher")
            val passphrase = DatabaseKeyManager(context).getOrCreatePassphrase()
            val factory = SupportOpenHelperFactory(passphrase)
            Room.databaseBuilder(context, HilalDatabase::class.java, "hilal-v2.db")
                .openHelperFactory(factory)
                .addMigrations(HilalDatabase.MIGRATION_1_2, HilalDatabase.MIGRATION_2_3, HilalDatabase.MIGRATION_3_4)
                .build()
                .also { instance = it }
        }
    }
}
