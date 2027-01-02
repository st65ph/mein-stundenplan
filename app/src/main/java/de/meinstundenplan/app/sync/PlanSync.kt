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
import de.meinstundenplan.app.data.cache.PlanCache
import de.meinstundenplan.app.data.model.PlanType
import de.meinstundenplan.app.ui.plan.subjectFilterPreferenceKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.concurrent.TimeUnit

private const val WORK_NAME = "plan-change-check"
private const val CHANNEL = "plan_changes"
private const val TEST_NOTIFICATION_ID = 1002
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

internal fun snapshotKey(schoolId: Long, server: Int, date: LocalDate) = "$schoolId:$server:$date"

/** Serialize deletion with active checks so they cannot recreate deleted snapshots. */
suspend fun removeSchoolWithSyncLock(context: Context, schoolId: Long, delete: suspend () -> Unit) = syncMutex.withLock {
    delete()
    val state = snapshotStore(context)
    state.edit().apply { state.all.keys.filter { it.startsWith("$schoolId:") }.forEach { remove(it) } }.apply()
}

internal fun daysToCheck(today: LocalDate): List<LocalDate> = generateSequence(today) { it.plusDays(1) }
    .filter { it.dayOfWeek != DayOfWeek.SATURDAY && it.dayOfWeek != DayOfWeek.SUNDAY }.take(5).toList()

suspend fun checkForChanges(context: Context) = syncMutex.withLock {
    if (!syncEnabled(context)) return@withLock
    val db = AppDatabase.getInstance(context)
    val secret = EncryptedSharedPreferences.create(context, "credentials", MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(), EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV, EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)
    val state = snapshotStore(context)
    // Earlier versions stored only hashes, which cannot reconstruct field-level changes.
    context.getSharedPreferences("plan_fingerprints", Context.MODE_PRIVATE).edit().clear().apply()
    val client = PlanClient(PlanCache.get(context))
    val days = daysToCheck(LocalDate.now())
    val changes = mutableListOf<String>()
    val schools = db.schoolDao().getAll()
    val displayPreferences = context.getSharedPreferences("plan_display", Context.MODE_PRIVATE)
    schools.forEach { school ->
        val favorites = db.favoriteDao().forSchool(school.id).mapNotNull { favorite ->
            val type = PlanType.entries.find { it.name == favorite.planType } ?: return@mapNotNull null
            FavoriteFilter(type, favorite.name, displayPreferences.getStringSet(subjectFilterPreferenceKey(school.id, type, favorite.name), emptySet())?.toSet() ?: emptySet())
        }
        val password = secret.getString(school.id.toString(), null) ?: return@forEach
        for (date in days) {
            try {
                val plan = client.load(school, password, PlanType.KLASSEN, date)
                if (!syncEnabled(context)) return@withLock
                val key = snapshotKey(school.id, school.serverSuffix, date)
                val current = snapshot(plan)
                val previous = state.getString(key, null)
                val prefix = "${school.displayName} · ${date.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM."))}"
                when {
                    previous == "missing" -> {
                        if (favorites.isEmpty()) changes += "Es gibt eine Veränderung."
                        else if (filterForFavorites(current, favorites).classes.isNotEmpty()) changes += "$prefix: Plan neu veröffentlicht"
                    }
                    previous != null -> {
                        val old = runCatching { decodeSnapshot(previous) }.getOrNull()
                        if (old != null) {
                            val relevant = notificationChanges(old, current, favorites)
                            changes += if (favorites.isEmpty()) relevant else relevant.map { "$prefix · $it" }
                        }
                    }
                }
                state.edit().putString(key, encodeSnapshot(current)).apply()
            } catch (e: CancellationException) { throw e }
            catch (_: PlanNotFoundException) {
                if (!syncEnabled(context)) return@withLock
                val key = snapshotKey(school.id, school.serverSuffix, date)
                val previous = state.getString(key, null)
                if (previous != null && previous != "missing") {
                    if (favorites.isEmpty()) changes += "Es gibt eine Veränderung."
                    else {
                        val old = runCatching { decodeSnapshot(previous) }.getOrNull()
                        if (old != null && filterForFavorites(old, favorites).classes.isNotEmpty()) changes += "${school.displayName} · ${date.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM."))}: Plan nicht mehr verfügbar"
                    }
                }
                state.edit().putString(key, "missing").apply()
            }
            catch (_: Exception) { /* Keep the previous baseline on failure. */ }
        }
    }
    // Bound storage to the current rolling window and configured schools.
    val activeKeys = schools.flatMap { school -> days.map { snapshotKey(school.id, school.serverSuffix, it) } }.toSet()
    state.edit().apply { state.all.keys.filter { it !in activeKeys }.forEach { remove(it) } }.apply()
    if (changes.isNotEmpty() && syncEnabled(context)) notifyPlanChange(context, changes.distinct())
}

internal fun notificationBlockReason(permissionGranted: Boolean, appEnabled: Boolean, channelEnabled: Boolean): String? = when {
    !permissionGranted -> "Android-Berechtigung nicht erteilt."
    !appEnabled -> "Benachrichtigungen sind in Android deaktiviert."
    !channelEnabled -> "Der Kanal für Stundenplanänderungen ist in Android deaktiviert."
    else -> null
}

fun notificationAvailability(context: Context): String? {
    val permissionGranted = Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    val manager = context.getSystemService(NotificationManager::class.java)
    return notificationBlockReason(permissionGranted, NotificationManagerCompat.from(context).areNotificationsEnabled(), manager.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE)
}

fun sendTestNotification(context: Context): Boolean = postNotification(context, listOf("Das ist eine Testbenachrichtigung."), TEST_NOTIFICATION_ID, true)

private fun notifyPlanChange(context: Context, changes: List<String>) {
    postNotification(context, changes, 1001, false)
}

private fun postNotification(context: Context, changes: List<String>, id: Int, test: Boolean): Boolean {
    if (notificationAvailability(context) != null) return false
    val manager = context.getSystemService(NotificationManager::class.java)
    manager.createNotificationChannel(NotificationChannel(CHANNEL, "Stundenplanänderungen", NotificationManager.IMPORTANCE_DEFAULT))
    val intent = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    val text = changes.take(8).joinToString("\n") + if (changes.size > 8) "\nund ${changes.size - 8} weitere Änderungen" else ""
    val publicNotification = NotificationCompat.Builder(context, CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_info)
        .setContentTitle("Stundenplan aktualisiert").setContentText("Es gibt Änderungen im Stundenplan.").build()
    val notification = NotificationCompat.Builder(context, CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_info)
        .setContentTitle(if (test) "Testbenachrichtigung" else "Stundenplan aktualisiert").setContentText(changes.first())
        .setStyle(NotificationCompat.BigTextStyle().bigText(text)).setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setPublicVersion(publicNotification)
        .setContentIntent(intent).setAutoCancel(true).build()
    return try { NotificationManagerCompat.from(context).notify(id, notification); true } catch (_: SecurityException) { false }
}
