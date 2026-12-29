package com.manifest.app.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.manifest.app.domain.Catalog
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

fun today(): Long = LocalDate.now().toEpochDay()

/* ---------- Settings (DataStore) ---------- */

private val Context.store by preferencesDataStore("settings")

data class Settings(
    val onboarded: Boolean = false,
    val theme: String = "Dark",
    val appBackground: String = "",
    val coachUrl: String = "",
    val remoteCoach: Boolean = false,
    val speechRate: Float = 0.9f,
    val ambient: String = "Off",
    val coachDay: Long = 0,
    val coachCount: Int = 0,
)

@Singleton
class SettingsRepository @Inject constructor(@ApplicationContext private val context: Context) {
    private val onboarded = booleanPreferencesKey("onboarded")
    private val theme = stringPreferencesKey("theme")
    private val background = stringPreferencesKey("appBackground")
    private val coachUrl = stringPreferencesKey("coachUrl")
    private val remote = booleanPreferencesKey("remoteCoach")
    private val rate = floatPreferencesKey("speechRate")
    private val ambient = stringPreferencesKey("ambient")
    private val coachDay = longPreferencesKey("coachDay")
    private val coachCount = intPreferencesKey("coachCount")

    val settings = context.store.data.map { p ->
        Settings(
            p[onboarded] ?: false, p[theme] ?: "Dark", p[background] ?: "", p[coachUrl] ?: "",
            p[remote] ?: false, p[rate] ?: 0.9f, p[ambient] ?: "Off", p[coachDay] ?: 0, p[coachCount] ?: 0,
        )
    }

    suspend fun save(s: Settings) {
        context.store.edit {
            it[onboarded] = s.onboarded; it[theme] = s.theme; it[background] = s.appBackground
            it[coachUrl] = s.coachUrl; it[remote] = s.remoteCoach; it[rate] = s.speechRate
            it[ambient] = s.ambient; it[coachDay] = s.coachDay; it[coachCount] = s.coachCount
        }
    }

    suspend fun change(block: (Settings) -> Settings) = save(block(settings.first()))
    suspend fun clear() { context.store.edit { it.clear() } }
}

/* ---------- Images ---------- */

/** Images are copied into private storage; the database stores only the file name. */
@Singleton
class ImageStore @Inject constructor(@ApplicationContext private val context: Context) {
    val dir: File get() = File(context.filesDir, "images").apply { mkdirs() }
    fun file(name: String) = File(dir, name)

    /** Returns the stored file name and its width/height ratio, or null if unreadable. */
    suspend fun import(uri: Uri): Pair<String, Float>? = withContext(Dispatchers.IO) {
        runCatching {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val longest = max(info.size.width, info.size.height)
                if (longest > 2048) {
                    decoder.setTargetSize(info.size.width * 2048 / longest, info.size.height * 2048 / longest)
                }
            }
            val name = "${UUID.randomUUID()}.png"
            file(name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val aspect = bitmap.width.toFloat() / bitmap.height
            bitmap.recycle()
            name to aspect
        }.getOrNull()
    }

    fun deleteAll() { dir.listFiles()?.forEach { it.delete() } }
}

/* ---------- Seeding ---------- */

@Singleton
class Seeder @Inject constructor(private val db: ManifestDb) {
    suspend fun seed() {
        if (db.affirmations().count() == 0) {
            db.affirmations().insert(Catalog.affirmations.map { (c, t) -> Affirmation(text = t, category = c) })
        }
    }
}

/* ---------- Backup / restore / delete ---------- */

@Singleton
class BackupRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: ManifestDb,
    private val images: ImageStore,
) {
    /** A zip holding data.json (every table) plus the images folder. Not encrypted. */
    suspend fun export(uri: Uri) = withContext(Dispatchers.IO) {
        val json = JSONObject().put("app", "MANIFEST").put("version", 1)
        db.runInTransaction {
            val sql = db.openHelper.writableDatabase
            ManifestDb.TABLES.forEach { table ->
                val rows = JSONArray()
                sql.query("SELECT * FROM $table").use { c ->
                    while (c.moveToNext()) {
                        val row = JSONObject()
                        for (i in 0 until c.columnCount) {
                            row.put(
                                c.getColumnName(i),
                                when (c.getType(i)) {
                                    Cursor.FIELD_TYPE_NULL -> JSONObject.NULL
                                    Cursor.FIELD_TYPE_INTEGER -> c.getLong(i)
                                    Cursor.FIELD_TYPE_FLOAT -> c.getDouble(i)
                                    else -> c.getString(i)
                                },
                            )
                        }
                        rows.put(row)
                    }
                }
                json.put(table, rows)
            }
        }
        val out = context.contentResolver.openOutputStream(uri, "wt") ?: error("Cannot write file")
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry("data.json"))
            zip.write(json.toString().toByteArray())
            images.dir.listFiles()?.forEach { f ->
                zip.putNextEntry(ZipEntry("images/${f.name}"))
                f.inputStream().use { it.copyTo(zip) }
            }
        }
    }

    /** Replaces all data with the backup. The database change is one transaction. */
    suspend fun restore(uri: Uri) = withContext(Dispatchers.IO) {
        var data: JSONObject? = null
        val staging = File(context.cacheDir, "restore").apply { deleteRecursively(); mkdirs() }
        val input = context.contentResolver.openInputStream(uri) ?: error("Cannot read file")
        ZipInputStream(input).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name.substringAfter("images/", "")
                if (entry.name == "data.json") data = JSONObject(zip.readBytes().decodeToString())
                else if (name.matches(Regex("[A-Za-z0-9-]+\\.png"))) File(staging, name).outputStream().use { zip.copyTo(it) }
            }
        }
        val json = data ?: error("Not a MANIFEST backup")
        require(json.optString("app") == "MANIFEST" && json.optInt("version") == 1) { "Unsupported backup" }
        db.runInTransaction {
            val sql = db.openHelper.writableDatabase
            ManifestDb.TABLES.asReversed().forEach { sql.execSQL("DELETE FROM $it") }
            ManifestDb.TABLES.forEach { table ->
                val columns = sql.query("SELECT * FROM $table LIMIT 0").use { it.columnNames.toSet() }
                val rows = json.getJSONArray(table)
                for (i in 0 until rows.length()) {
                    val row = rows.getJSONObject(i)
                    val values = ContentValues()
                    row.keys().forEach { key ->
                        require(key in columns) { "Unknown column in backup" }
                        when (val v = row.get(key)) {
                            JSONObject.NULL -> values.putNull(key)
                            is Int -> values.put(key, v)
                            is Long -> values.put(key, v)
                            is Number -> values.put(key, v.toDouble())
                            else -> values.put(key, v.toString())
                        }
                    }
                    sql.insert(table, SQLiteDatabase.CONFLICT_REPLACE, values)
                }
            }
        }
        images.deleteAll()
        staging.listFiles()?.forEach { it.copyTo(images.file(it.name), overwrite = true) }
        staging.deleteRecursively()
        db.invalidationTracker.refreshVersionsAsync()
    }

    suspend fun wipe() = withContext(Dispatchers.IO) {
        db.clearAllTables()
        images.deleteAll()
    }
}
