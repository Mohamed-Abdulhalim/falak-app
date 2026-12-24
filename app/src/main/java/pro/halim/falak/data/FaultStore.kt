package pro.halim.falak.data

import android.content.Context
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

sealed interface UpdateResult {
    data class Updated(val pack: Pack, val added: Int) : UpdateResult
    data object Current : UpdateResult
    data object Offline : UpdateResult
    data object Rejected : UpdateResult
}

class FaultStore(
    private val context: Context,
    private val fetch: () -> String,
) {
    private val file = File(context.filesDir, "faults.json")
    private val prefs = context.getSharedPreferences("falak", Context.MODE_PRIVATE)

    fun load(): Pack {
        val bundled = PackParser.parse(
            context.assets.open("faults.json").bufferedReader().use { it.readText() },
        )
        val downloaded = try {
            if (file.exists()) PackParser.parse(file.readText()) else null
        } catch (e: Exception) {
            null
        }
        return if (downloaded != null && downloaded.version > bundled.version) downloaded else bundled
    }

    fun update(current: Pack): UpdateResult {
        val text = try {
            fetch()
        } catch (e: IOException) {
            return UpdateResult.Offline
        }
        val pack = try {
            PackParser.parse(text)
        } catch (e: BadPack) {
            return UpdateResult.Rejected
        }
        if (pack.version <= current.version) return UpdateResult.Current
        val temp = File(context.filesDir, "faults.json.new")
        try {
            temp.writeText(text)
            if (!temp.renameTo(file)) return UpdateResult.Rejected
        } catch (e: IOException) {
            return UpdateResult.Rejected
        }
        return UpdateResult.Updated(pack, pack.faults.count { it.id !in current.byId })
    }

    fun loadProgress(): Progress = ProgressCodec.decode(prefs.getString("progress", null))

    fun saveProgress(progress: Progress) {
        prefs.edit().putString("progress", ProgressCodec.encode(progress)).apply()
    }
}

object Download {
    private const val LIMIT = 4 * 1024 * 1024

    fun text(address: String): String {
        val connection = URL(address).openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 15_000
        connection.useCaches = false
        try {
            if (connection.responseCode != 200) throw IOException("HTTP ${connection.responseCode}")
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            connection.inputStream.use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    out.write(buffer, 0, read)
                    if (out.size() > LIMIT) throw IOException("too large")
                }
            }
            return out.toString("UTF-8")
        } finally {
            connection.disconnect()
        }
    }
}
