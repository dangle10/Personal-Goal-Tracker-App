package com.example.personalgoaltracker

import org.json.JSONObject

internal sealed class AiAction {
    data class Task(val goalId: Long, val name: String, val due: String, val importance: Int) : AiAction()
    data class Event(val name: String, val date: String, val start: Int, val end: Int, val taskId: Long?, val goalId:Long?=null) : AiAction()
}
internal data class AiReply(val text: String, val actions: List<AiAction>, val discarded: Int, val model:String="")

internal object AiModels {
    // AI output is untrusted. No SQL, deletes, updates or executable commands are accepted.
    fun parse(raw: String): AiReply {
        require(raw.length <= 60000) { "Phản hồi AI quá dài." }
        val obj = JSONObject(raw.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim())
        val text = obj.getString("answer").trim().take(12000)
        require(text.isNotEmpty()) { "AI không trả về nội dung." }
        val arr = obj.optJSONArray("actions")
        val actions = mutableListOf<AiAction>()
        var discarded = 0
        if (arr != null) {
            for (i in 0 until minOf(arr.length(), 30)) {
                try {
                    val a = arr.getJSONObject(i)
                    fun integer(key: String): Long {
                        val v = a.get(key)
                        require(v is Int || v is Long)
                        return (v as Number).toLong()
                    }
                    fun date(key: String) = a.getString(key).also { require(PgtDates.valid(it)) }
                    val name = a.getString("name").trim()
                    require(name.length in 1..120)
                    actions += when (a.getString("type")) {
                        "task" -> AiAction.Task(integer("goal_id").also { require(it > 0) }, name, date("due"), integer("importance").also { require(it in 1L..3L) }.toInt())
                        "event" -> AiAction.Event(name, date("date"), integer("start_min").also { require(it in 0L..1439L) }.toInt(), integer("end_min").also { require(it in 1L..1440L) }.toInt(), integer("task_id").also { require(it >= 0) }.takeIf { it != 0L })
                        else -> error("Unsupported action")
                    }
                } catch (_: Exception) { discarded++ }
            }
            discarded += (arr.length() - 30).coerceAtLeast(0)
        }
        return AiReply(text, actions.distinct(), discarded)
    }
}
