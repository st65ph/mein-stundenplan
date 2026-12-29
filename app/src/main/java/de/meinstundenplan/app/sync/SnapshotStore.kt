package de.meinstundenplan.app.sync

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONArray
import org.json.JSONObject

internal fun snapshotStore(context: Context) = EncryptedSharedPreferences.create(context, "plan_snapshots", MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(), EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV, EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)

internal fun encodeSnapshot(snapshot: PlanSnapshot): String = JSONObject().apply {
    put("version", 1)
    put("classes", JSONObject().apply {
        snapshot.classes.forEach { (name, lessons) -> put(name, JSONArray().apply {
            lessons.forEach { l -> put(JSONObject().apply {
                put("period", l.period); put("start", l.start); put("end", l.end); put("subject", l.subject)
                put("teacher", l.teacher); put("room", l.room); put("course", l.course); put("info", l.info)
                put("subjectChanged", l.subjectChanged); put("teacherChanged", l.teacherChanged); put("roomChanged", l.roomChanged); put("cancelled", l.cancelled)
            }) }
        }) }
    })
}.toString()

internal fun decodeSnapshot(encoded: String): PlanSnapshot {
    val root = JSONObject(encoded); require(root.getInt("version") == 1)
    val classes = root.getJSONObject("classes")
    val result = mutableMapOf<String, List<LessonSnapshot>>()
    val names = classes.keys()
    while (names.hasNext()) {
        val name = names.next(); val array = classes.getJSONArray(name)
        result[name] = (0 until array.length()).map { index ->
            val l = array.getJSONObject(index)
            LessonSnapshot(l.getInt("period"), l.getString("start"), l.getString("end"), l.getString("subject"), l.getString("teacher"),
                l.getString("room"), l.getString("course"), l.getString("info"), l.getBoolean("subjectChanged"), l.getBoolean("teacherChanged"), l.getBoolean("roomChanged"), l.getBoolean("cancelled"))
        }
    }
    return PlanSnapshot(result)
}
