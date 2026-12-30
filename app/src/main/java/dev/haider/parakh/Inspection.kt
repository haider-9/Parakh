package dev.haider.parakh

import android.content.Context
import android.os.Build
import android.app.usage.StorageStatsManager
import android.os.storage.StorageManager
import org.json.JSONArray
import org.json.JSONObject
import java.text.DateFormat
import java.util.Date

enum class Test(val label: String) {
    DISPLAY("Display"), TOUCH("Touchscreen"), BUTTONS("Buttons"), CAMERA("Cameras"),
    AUDIO("Speaker & mic"), BATTERY("Battery & charging"), SYSTEM("Software integrity"), PTA("PTA / IMEI")
}

enum class Status(val label: String) { PASS("Passed"), FAIL("Failed"), REVIEW("Check manually"), SKIP("Skipped") }
data class Finding(val test: Test, val status: Status, val note: String)
data class Report(val time: Long, val device: String, val results: List<Finding>) {
    val date get() = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(time))
    val summary get() = "${results.count { it.status == Status.PASS }} of ${results.size} passed"
    fun text() = buildString {
        appendLine("Parakh · $device")
        appendLine("$date · $summary")
        results.sortedBy { it.status == Status.PASS }.forEach {
            appendLine("${it.test.label} — ${it.status.label}: ${it.note}")
        }
        append("Guided inspection only. Software and PTA checks do not certify IMEI authenticity.")
    }

    fun encode() = JSONObject().put("time", time).put("device", device).put("results",
        JSONArray().apply {
            results.forEach { put(JSONArray(listOf(it.test.name, it.status.name, it.note))) }
        }).toString()

    companion object {
        fun decode(raw: String): Report {
            val obj = JSONObject(raw)
            val items = obj.getJSONArray("results")
            return Report(obj.getLong("time"), obj.getString("device"), List(items.length()) {
                val row = items.getJSONArray(it)
                Finding(Test.valueOf(row.getString(0)), Status.valueOf(row.getString(1)), row.getString(2))
            })
        }
    }
}

class Archive(context: Context) {
    private val prefs = context.getSharedPreferences("inspections", Context.MODE_PRIVATE)
    fun read(): List<Report> = prefs.all.values.mapNotNull { value ->
        runCatching { Report.decode(value as String) }.getOrNull()
    }.sortedByDescending { it.time }
    fun save(report: Report) {
        val editor = prefs.edit().putString(report.time.toString(), report.encode())
        read().filter { it.time != report.time }.drop(29).forEach { editor.remove(it.time.toString()) }
        editor.apply()
    }
    fun clear() = prefs.edit().clear().apply()
}

fun deviceName(): String {
    val brand = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }
    return if (Build.MODEL.startsWith(brand, true)) Build.MODEL else "$brand ${Build.MODEL}"
}

fun deviceDetails(context: Context): String {
    val bytes = runCatching {
        context.getSystemService(StorageStatsManager::class.java).getTotalBytes(StorageManager.UUID_DEFAULT)
    }.getOrDefault(0)
    return "Android ${Build.VERSION.RELEASE}" + if (bytes > 0) "  ·  ${bytes / 1_000_000_000} GB" else ""
}
