package de.meinstundenplan.app.sync

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import androidx.work.*
import de.meinstundenplan.app.MainActivity
import de.meinstundenplan.app.PlanClient
import de.meinstundenplan.app.PlanNotFoundException
import de.meinstundenplan.app.data.local.AppDatabase
import de.meinstundenplan.app.data.model.PlanType
import de.meinstundenplan.app.data.model.TimetableDay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.security.MessageDigest
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.concurrent.TimeUnit

private const val WORK_NAME = "plan-change-check"
private const val CHANNEL = "plan_changes"
private val syncMutex = Mutex()

fun syncPreferences(context: Context) = context.getSharedPreferences("plan_sync", Context.MODE_PRIVATE)
fun syncEnabled(context: Context) = syncPreferences(context).getBoolean("enabled", false)
fun syncInterval(context: Context) = syncPreferences(context).getInt("minutes", 5).coerceIn(5, 1440)

fun schedulePlanChecks(context: Context) {
    val manager = WorkManager.getInstance(context)
    if (!syncEnabled(context)) { manager.cancelUniqueWork(WORK_NAME); return }
    val interval = maxOf(15, syncInterval(context)).toLong()
    val request = PeriodicWorkRequestBuilder<PlanCheckWorker>(interval, TimeUnit.MINUTES)
        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
    manager.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
}

class PlanCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        if (!syncEnabled(applicationContext)) return Result.success()
        return try { checkForChanges(applicationContext); Result.success() }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { Result.retry() }
    }
}

internal fun daysToCheck(today: LocalDate): List<LocalDate> = generateSequence(today) { it.plusDays(1) }
    .filter { it.dayOfWeek != DayOfWeek.SATURDAY && it.dayOfWeek != DayOfWeek.SUNDAY }.take(5).toList()

// Stable content only: timestamps and XML order do not themselves indicate a lesson change.
internal fun planFingerprint(day: TimetableDay): String {
    val content = buildString {
        day.classes.toSortedMap().forEach { (name, plan) ->
            append(name.length).append(':').append(name)
            plan.lessons.map { lesson -> listOf(lesson.period, lesson.startTime, lesson.endTime, lesson.subject,
                lesson.subjectChanged, lesson.teacher, lesson.teacherChanged, lesson.room, lesson.roomChanged,
                lesson.courseNumber, lesson.info, lesson.isCancelled).joinToString("") { value ->
                    val text = value?.toString() ?: ""; "${text.length}:$text"
                } }.sorted().forEach { append(it.length).append(':').append(it) }
        }
    }
    return MessageDigest.getInstance("SHA-256").digest(content.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
}

suspend fun checkForChanges(context: Context) = syncMutex.withLock {
    if (!syncEnabled(context)) return@withLock
    val db = AppDatabase.getInstance(context)
    val secret = EncryptedSharedPreferences.create(context, "credentials", MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(), EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV, EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)
    val state = context.getSharedPreferences("plan_fingerprints", Context.MODE_PRIVATE)
    val client = PlanClient()
    val days = daysToCheck(LocalDate.now())
    var changed = false
    db.schoolDao().getAll().forEach { school ->
        val password = secret.getString(school.id.toString(), null) ?: return@forEach
        for (date in days) {
            try {
                val plan = client.load(school, password, PlanType.KLASSEN, date)
                val key = "${school.id}:${date}"
                val hash = planFingerprint(plan)
                val previous = state.getString(key, null)
                if (previous != null && previous != hash) changed = true
                state.edit().putString(key, hash).apply()
            } catch (e: CancellationException) { throw e }
            catch (_: PlanNotFoundException) {
                val key = "${school.id}:${date}"
                val previous = state.getString(key, null)
                if (previous != null && previous != "missing") changed = true
                state.edit().putString(key, "missing").apply()
            }
            catch (_: Exception) { /* Keep the previous baseline on failure. */ }
        }
    }
    // Bound storage to the current rolling window and configured schools.
    val activeKeys = db.schoolDao().getAll().flatMap { school -> days.map { "${school.id}:$it" } }.toSet()
    state.edit().apply { state.all.keys.filter { it !in activeKeys }.forEach { remove(it) } }.apply()
    if (changed && syncEnabled(context)) notifyPlanChange(context)
}

private fun notifyPlanChange(context: Context) {
    if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
    val manager = context.getSystemService(NotificationManager::class.java)
    manager.createNotificationChannel(NotificationChannel(CHANNEL, "Stundenplanänderungen", NotificationManager.IMPORTANCE_DEFAULT))
    val intent = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    val notification = NotificationCompat.Builder(context, CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_info)
        .setContentTitle("Stundenplan aktualisiert").setContentText("Ein Klassenplan hat sich geändert. Öffne die App für Details.")
        .setContentIntent(intent).setAutoCancel(true).build()
    try { NotificationManagerCompat.from(context).notify(1001, notification) } catch (_: SecurityException) { }
}
