package org.hilalcalendar.app.data

import android.content.Context
import androidx.room.Room
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import java.io.File
import java.time.Instant

object DatabaseFactory {
    @Volatile private var instance: HilalDatabase? = null

    fun get(context: Context): HilalDatabase = instance ?: synchronized(this) {
        instance ?: run {
            try {
                build(context)
            } catch (error: Exception) {
                if (!isRecoverableDatabaseError(error)) throw error
                recover(context)
                build(context)
            }.also { instance = it }
        }
    }

    private fun build(context: Context): HilalDatabase {
        System.loadLibrary("sqlcipher")
        val passphrase = DatabaseKeyManager(context).getOrCreatePassphrase()
        val factory = SupportOpenHelperFactory(passphrase)
        return Room.databaseBuilder(context, HilalDatabase::class.java, "hilal-v2.db")
            .openHelperFactory(factory)
            .addMigrations(HilalDatabase.MIGRATION_1_2, HilalDatabase.MIGRATION_2_3, HilalDatabase.MIGRATION_3_4)
            .build()
            .also { it.openHelper.writableDatabase }
    }

    private fun isRecoverableDatabaseError(error: Exception): Boolean {
        val text = (error.message.orEmpty() + "\n" + error.stackTraceToString()).lowercase()
        return text.contains("migration") ||
            text.contains("malformed") ||
            text.contains("not a database") ||
            text.contains("cannot access database") ||
            text.contains("database is encrypted") ||
            text.contains("bad database")
    }

    private fun recover(context: Context) {
        val databaseDirectory = context.getDatabasePath("hilal-v2.db").parentFile ?: return
        val suffix = Instant.now().epochSecond
        listOf("hilal-v2.db", "hilal-v2.db-wal", "hilal-v2.db-shm", "hilal-v2.db-journal").forEach { name ->
            val source = File(databaseDirectory, name)
            if (!source.exists()) return@forEach
            val preserved = File(databaseDirectory, "$name.recovery-$suffix")
            runCatching { source.renameTo(preserved) }
        }
        context.getSharedPreferences("db_key_envelope", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }
}
