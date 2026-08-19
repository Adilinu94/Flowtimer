package com.flowtimer.app.data.db

import android.content.Context
import com.flowtimer.app.entity.ExerciseEntity
import org.json.JSONArray

/**
 * Seeds the exercise library from assets/exercises.json on first launch
 * (Phase 11). The asset is pre-filtered and pre-mapped by
 * scripts/build_exercise_assets.py — 991 weighted strength exercises,
 * English cues — so seeding is a plain JSON → Room insert (org.json, no
 * serialization dependency; Bauplan §5).
 */
object Seeder {

    private const val ASSET = "exercises.json"

    suspend fun seedIfEmpty(context: Context, db: FlowtimerDatabase) {
        if (db.exerciseDao().count() > 0) return
        seed(context, db)
    }

    suspend fun seed(context: Context, db: FlowtimerDatabase) {
        val raw = context.assets.open(ASSET).bufferedReader().use { it.readText() }
        val entities = parse(raw)
        db.exerciseDao().insertAll(entities)
    }

    /** "Alle Daten löschen" (Phase 15): user data becomes real zeros; the library is re-seeded. */
    suspend fun clearAll(db: FlowtimerDatabase) {
        db.setLogDao().clear()
        db.sessionDao().clearSets()
        db.sessionDao().clearSessions()
        db.targetDao().clear()
    }

    fun parse(raw: String): List<ExerciseEntity> {
        val arr = JSONArray(raw)
        val out = ArrayList<ExerciseEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val cues = o.optJSONArray("cues") ?: JSONArray()
            val sb = StringBuilder()
            for (c in 0 until cues.length()) {
                if (c > 0) sb.append("||")
                sb.append(cues.getString(c))
            }
            val mid = o.optString("mediaId")
            out.add(
                ExerciseEntity(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    muscle = o.getString("muscle"),
                    equipment = o.getString("equipment"),
                    level = o.getString("level"),
                    target = o.getString("target"),
                    secondaryMuscles = o.optString("secondaryMuscles"),
                    reps = o.optString("reps", "10"),
                    mediaId = if (mid.isNullOrBlank()) null else mid,
                    cues = sb.toString(),
                    hasGif = o.optBoolean("hasGif", false),
                ),
            )
        }
        return out
    }
}
