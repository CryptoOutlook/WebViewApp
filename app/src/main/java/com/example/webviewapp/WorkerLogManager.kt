package com.example.webviewapp

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong

// ┌──────────────────────────────────────────────────────────┐
// │  LOG SEVERITY LEVELS                                     │
// │  Color-codes each log line so errors, warnings, and      │
// │  successful page loads stand out at a glance.            │
// └──────────────────────────────────────────────────────────┘
enum class LogLevel(val tag: String) {
    INFO("INFO"),
    SUCCESS("OK"),
    WARN("WARN"),
    ERROR("ERR")
}

// ┌──────────────────────────────────────────────────────────┐
// │  SINGLE LOG ENTRY                                        │
// │  Stores the exact date & time, which worker (or System)  │
// │  created the message, its severity, and the text.        │
// └──────────────────────────────────────────────────────────┘
data class LogEntry(
    val id: Long,
    val timestampMs: Long,
    val slot: Int,       // 0..4 = Worker 1..5, -1 = System / Network
    val source: String,
    val level: LogLevel,
    val message: String
)

// ┌──────────────────────────────────────────────────────────┐
// │  WORKER LOG MANAGER                                      │
// │  Keeps a rolling history of the latest 250 events with   │
// │  full date & time, and automatically saves them to       │
// │  local .txt and .json files when enabled in Settings.    │
// └──────────────────────────────────────────────────────────┘
object WorkerLogManager {

    private const val MAX_LOGS = 250
    private const val TXT_FILE_NAME = "webpulse_logs.txt"
    private const val JSON_FILE_NAME = "webpulse_logs.json"

    private val idCounter = AtomicLong(0L)
    private val entries = CopyOnWriteArrayList<LogEntry>()
    private val dateTimeFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
    private val fileExecutor = Executors.newSingleThreadExecutor()

    @Volatile
    private var appContext: Context? = null

    fun init(context: Context) {
        if (appContext == null) {
            appContext = context.applicationContext
        }
    }

    fun log(slot: Int, source: String, level: LogLevel, message: String) {
        val entry = LogEntry(
            id = idCounter.incrementAndGet(),
            timestampMs = System.currentTimeMillis(),
            slot = slot,
            source = source,
            level = level,
            message = message
        )
        entries.add(entry)
        while (entries.size > MAX_LOGS) {
            entries.removeAt(0)
        }

        val ctx = appContext
        if (ctx != null && SessionStorage(ctx).getAutoSaveLogs()) {
            persistEntryAsync(ctx, entry, entries.toList())
        }
    }

    // Returns logs filtered by worker slot (null = all logs, -1 = System/Network)
    fun getLogs(filterSlot: Int? = null): List<LogEntry> {
        if (filterSlot == null) return entries.toList()
        return entries.filter { it.slot == filterSlot }
    }

    fun clear(filterSlot: Int? = null) {
        if (filterSlot == null) {
            entries.clear()
            appContext?.let { ctx ->
                fileExecutor.execute {
                    val dir = getLogDirectory(ctx)
                    File(dir, TXT_FILE_NAME).delete()
                    File(dir, JSON_FILE_NAME).delete()
                }
            }
        } else {
            entries.removeAll { it.slot == filterSlot }
            appContext?.let { ctx ->
                if (SessionStorage(ctx).getAutoSaveLogs()) {
                    rewriteFilesAsync(ctx, entries.toList())
                }
            }
        }
    }

    fun formatTime(timestampMs: Long): String = synchronized(dateTimeFormat) {
        dateTimeFormat.format(Date(timestampMs))
    }

    fun getLogDirectory(context: Context): File {
        val base = context.getExternalFilesDir("logs") ?: File(context.filesDir, "logs")
        if (!base.exists()) base.mkdirs()
        return base
    }

    fun getLogPathsSummary(context: Context): String {
        val dir = getLogDirectory(context)
        return "${dir.absolutePath}/webpulse_logs (.txt & .json)"
    }

    private fun persistEntryAsync(context: Context, entry: LogEntry, snapshot: List<LogEntry>) {
        fileExecutor.execute {
            try {
                val dir = getLogDirectory(context)

                // 1. Append readable line to webpulse_logs.txt
                val txtFile = File(dir, TXT_FILE_NAME)
                val line = "[${formatTime(entry.timestampMs)}] [${entry.level.tag}] ${entry.source}: ${entry.message}\n"
                txtFile.appendText(line)

                // 2. Write structured JSON array to webpulse_logs.json
                writeJsonFile(File(dir, JSON_FILE_NAME), snapshot)
            } catch (_: Exception) {
            }
        }
    }

    private fun rewriteFilesAsync(context: Context, snapshot: List<LogEntry>) {
        fileExecutor.execute {
            try {
                val dir = getLogDirectory(context)
                val txtFile = File(dir, TXT_FILE_NAME)
                val sb = StringBuilder()
                snapshot.forEach { entry ->
                    sb.append("[${formatTime(entry.timestampMs)}] [${entry.level.tag}] ${entry.source}: ${entry.message}\n")
                }
                txtFile.writeText(sb.toString())
                writeJsonFile(File(dir, JSON_FILE_NAME), snapshot)
            } catch (_: Exception) {
            }
        }
    }

    private fun writeJsonFile(jsonFile: File, snapshot: List<LogEntry>) {
        val array = JSONArray()
        snapshot.forEach { entry ->
            val obj = JSONObject().apply {
                put("id", entry.id)
                put("timestampMs", entry.timestampMs)
                put("dateTime", formatTime(entry.timestampMs))
                put("slot", entry.slot)
                put("source", entry.source)
                put("level", entry.level.tag)
                put("message", entry.message)
            }
            array.put(obj)
        }
        jsonFile.writeText(array.toString(2))
    }
}
