package com.example.personalgoaltracker

import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.TimeZone

internal object AiContextBuilder {
    // Only business fields are sent. No account identifiers, passwords, tokens, journal text or email.
    fun build(store: PgtStore, preferredGoal:Long=0): JSONObject {
        val today = PgtDates.today()
        val goals = store.goals()
        val tasks = store.tasks()
        val chosenGoals = goals.filter { !store.completed(it) }.sortedByDescending{it.id==preferredGoal}.take(25)
        val ids = chosenGoals.map { it.id }.toSet()
        val chosenTasks = tasks.filter { !it.done && it.goalId in ids }.sortedByDescending { store.priority(it) }.take(60)
        val events = store.events()
        val now = Calendar.getInstance()
        val currentMinute = now.get(Calendar.HOUR_OF_DAY)*60 + now.get(Calendar.MINUTE)
        val free = JSONArray()
        val busy = JSONArray()
        for (offset in 0..29) {
            val date = PgtDates.add(today, offset)
            val existing = events.filter { store.onDate(it, date) }.sortedBy { it.start }
            val intervals = JSONArray()
            val slots = JSONArray()
            var cursor = if (offset == 0) maxOf(360, currentMinute+1) else 360
            for (e in existing) {
                intervals.put(JSONArray().put(e.start).put(e.end))
                if (e.start > cursor && cursor < 1320) {
                    val end = minOf(1320, e.start)
                    if (end-cursor >= 15) slots.put(JSONArray().put(cursor).put(end))
                }
                cursor = maxOf(cursor,e.end)
            }
            if (1320-cursor >= 15) slots.put(JSONArray().put(cursor).put(1320))
            free.put(JSONObject().put("date",date).put("slots_min",slots))
            busy.put(JSONObject().put("date",date).put("intervals_min",intervals))
        }
        val result = JSONObject().put("today",today).put("local_minute",currentMinute)
            .put("timezone",TimeZone.getDefault().id).put("schedule_until",PgtDates.add(today,29))
            .put("goals_total",goals.size).put("goals_completed",goals.count { store.completed(it) })
            .put("goals",JSONArray().apply { chosenGoals.forEach { g -> put(JSONObject().put("id",g.id).put("name",g.name.take(120)).put("created",g.created).put("due",g.due).put("category",g.category).put("measure",store.progressText(g)).put("progress",store.progress(g)).put("risk",store.risk(g)).put("journal_count",store.journals(g.id).size)) } })
            .put("tasks",JSONArray().apply { chosenTasks.forEach { t -> put(JSONObject().put("id",t.id).put("goal_id",t.goalId).put("name",t.name.take(120)).put("due",t.due).put("importance",t.importance).put("priority",store.priority(t))) } })
            .put("busy",busy).put("free",free)
            .put("limited",chosenGoals.size < goals.count { !store.completed(it) } || chosenTasks.size < tasks.count { !it.done })
        require(result.toString().length <= 120000) { "Dữ liệu lịch quá lớn để gửi AI. Hãy dùng câu hỏi không kèm dữ liệu." }
        return result
    }
}
