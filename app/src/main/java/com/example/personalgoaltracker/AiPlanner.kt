package com.example.personalgoaltracker

import java.util.Calendar

internal object AiPlanner {
    fun validate(store: PgtStore, action: AiAction): String? {
        val today = PgtDates.today()
        return when(action) {
            is AiAction.Task -> {
                val g = store.goal(action.goalId)
                when {
                    g == null -> "Mục tiêu không còn tồn tại"
                    store.completed(g) -> "Mục tiêu đã hoàn thành"
                    action.name.trim().length !in 1..120 -> "Tên không hợp lệ"
                    !PgtDates.valid(action.due) || action.due < maxOf(today,g.created) || action.due > g.due -> "Hạn công việc không hợp lệ"
                    action.importance !in 1..3 -> "Mức ưu tiên không hợp lệ"
                    store.tasks(g.id).any { it.name.trim().equals(action.name.trim(),true) } -> "Công việc cùng tên đã tồn tại"
                    else -> null
                }
            }
            is AiAction.Event -> {
                val now = Calendar.getInstance()
                val minute = now.get(Calendar.HOUR_OF_DAY)*60 + now.get(Calendar.MINUTE)
                val goal=action.goalId?.let{store.goal(it)}
                val task = action.taskId?.let { id -> store.tasks().firstOrNull { it.id == id } }
                when {
                    action.name.trim().length !in 1..120 -> "Tên không hợp lệ"
                    !PgtDates.valid(action.date) || action.date < today || action.date > PgtDates.add(today,29) -> "Ngày nằm ngoài 30 ngày tới"
                    action.start !in 360..1319 || action.end !in 361..1320 || action.end-action.start < 15 -> "Giờ không hợp lệ (06:00–22:00, tối thiểu 15 phút)"
                    action.date == today && action.start <= minute -> "Giờ bắt đầu đã qua"
                    action.goalId!=null && (goal==null || store.completed(goal) || action.date>goal.due) -> "Mục tiêu không còn hợp lệ hoặc quá hạn"
                    action.goalId!=null && task!=null && task.goalId!=action.goalId -> "Công việc không thuộc mục tiêu"
                    action.taskId != null && (task == null || task.done || action.date > task.due) -> "Công việc liên kết không còn hợp lệ hoặc quá hạn"
                    store.conflict(PgtEvent(0,action.name,action.date,action.start,action.end,false,action.taskId)) -> "Trùng lịch hiện tại"
                    else -> null
                }
            }
        }
    }
    fun save(store: PgtStore, actions: List<AiAction>): Int {
        require(actions.isNotEmpty() && actions.size <= 30) { "Chọn từ 1 đến 30 đề xuất." }
        val db = store.writableDatabase
        db.beginTransaction()
        try {
            for (a in actions) {
                // Also sees earlier inserts in this transaction; rolls all back if any overlap.
                validate(store,a)?.let { error(it) }
                when(a) {
                    is AiAction.Task -> store.saveTask(null,a.goalId,a.name.trim(),a.due,a.importance)
                    is AiAction.Event -> checkNotNull(store.saveEvent(PgtEvent(0,a.name.trim(),a.date,a.start,a.end,false,a.taskId,true,a.goalId))) { "Trùng giờ" }
                }
            }
            db.setTransactionSuccessful()
            return actions.size
        } finally { db.endTransaction() }
    }
}
