package com.example.webviewapp

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList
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
// │  Stores the exact time, which worker (or System/Network) │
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
// │  Keeps a rolling history of the latest 250 events from   │
// │  all 5 workers, JS consoles, and network speed tests.    │
// └──────────────────────────────────────────────────────────┘
object WorkerLogManager {

    private const val MAX_LOGS = 250
    private val idCounter = AtomicLong(0L)
    private val entries = CopyOnWriteArrayList<LogEntry>()
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)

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
    }

    // Returns logs filtered by worker slot (null = all logs, -1 = System/Network)
    fun getLogs(filterSlot: Int? = null): List<LogEntry> {
        if (filterSlot == null) return entries.toList()
        return entries.filter { it.slot == filterSlot }
    }

    fun clear(filterSlot: Int? = null) {
        if (filterSlot == null) {
            entries.clear()
        } else {
            entries.removeAll { it.slot == filterSlot }
        }
    }

    fun formatTime(timestampMs: Long): String = synchronized(timeFormat) {
        timeFormat.format(Date(timestampMs))
    }
}
