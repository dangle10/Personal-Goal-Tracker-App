package com.example.personalgoaltracker

import android.content.Context
import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

data class PgtGoal(val id: Long, val name: String, val created: String, val due: String, val category: String = "Cá nhân", val description: String = "", val unit: String = "", val target: Double = 0.0)
data class PgtMetric(val id:Long,val date:String,val amount:Double,val note:String)
data class PgtTask(val id: Long, val goalId: Long, val name: String, val due: String, val importance: Int, val done: Boolean)
data class PgtEvent(val id: Long, val name: String, val date: String, val start: Int, val end: Int, val weekly: Boolean, val taskId: Long?, val ai: Boolean = false, val goalId:Long? = null)
data class PgtJournal(val id: Long, val date: String, val note: String)

object PgtDates {
    private fun format() = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
    fun today() = format().format(Date())
    fun date(s: String): Date = requireNotNull(format().parse(s))
    fun valid(s: String) = try { format().format(date(s)) == s } catch (_: Exception) { false }
    fun cal(s: String) = Calendar.getInstance().apply { time = date(s) }
    fun iso(c: Calendar) = format().format(c.time)
    fun add(s: String, n: Int) = iso(cal(s).apply { add(Calendar.DAY_OF_YEAR, n) })
    fun days(a: String, b: String): Int { // calendar days, independent of daylight saving
        val f = format().apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }
        return ((requireNotNull(f.parse(b)).time - requireNotNull(f.parse(a)).time) / 86400000L).toInt()
    }
    fun display(s: String) = SimpleDateFormat("dd/MM/yyyy", Locale.US).format(date(s))
    fun time(m: Int) = String.format(Locale.US, "%02d:%02d", m / 60, m % 60)
    fun minutes(s: String): Int? { val p = s.split(':'); if (p.size != 2) return null; val h=p[0].toIntOrNull() ?: return null; val m=p[1].toIntOrNull() ?: return null; return if (h in 0..23 && m in 0..59 || h==24 && m==0) h*60+m else null }
    fun monday(s: String) = add(s, -((cal(s).get(Calendar.DAY_OF_WEEK)+5)%7))
}

class PgtStore private constructor(context: Context, accountId:Long) : SQLiteOpenHelper(context, "pgt_user_${accountId}.db", null, 2) {
    companion object {
        private val instances = mutableMapOf<Long,PgtStore>()
        @Synchronized fun get(context: Context): PgtStore { val id=PgtSession.id(context); check(id>0){"Chưa đăng nhập"}; return instances.getOrPut(id){PgtStore(context.applicationContext,id)} }
    }
    override fun onConfigure(db: SQLiteDatabase) { db.setForeignKeyConstraintsEnabled(true) }
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE goals(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, created TEXT NOT NULL, due TEXT NOT NULL, category TEXT NOT NULL DEFAULT 'Cá nhân', description TEXT NOT NULL DEFAULT '', unit TEXT NOT NULL DEFAULT '', target REAL NOT NULL DEFAULT 0)")
        db.execSQL("CREATE TABLE tasks(id INTEGER PRIMARY KEY AUTOINCREMENT, goal_id INTEGER NOT NULL REFERENCES goals(id) ON DELETE CASCADE, name TEXT NOT NULL, due TEXT NOT NULL, importance INTEGER NOT NULL, done INTEGER NOT NULL DEFAULT 0)")
        db.execSQL("CREATE TABLE events(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, date TEXT NOT NULL, start_min INTEGER NOT NULL, end_min INTEGER NOT NULL, weekly INTEGER NOT NULL DEFAULT 0, task_id INTEGER REFERENCES tasks(id) ON DELETE SET NULL, ai INTEGER NOT NULL DEFAULT 0, goal_id INTEGER REFERENCES goals(id) ON DELETE SET NULL)")
        db.execSQL("CREATE TABLE journals(id INTEGER PRIMARY KEY AUTOINCREMENT, goal_id INTEGER NOT NULL REFERENCES goals(id) ON DELETE CASCADE, date TEXT NOT NULL, note TEXT NOT NULL)")
        db.execSQL("CREATE TABLE metrics(id INTEGER PRIMARY KEY AUTOINCREMENT, goal_id INTEGER NOT NULL REFERENCES goals(id) ON DELETE CASCADE, date TEXT NOT NULL, amount REAL NOT NULL CHECK(amount>0), note TEXT NOT NULL DEFAULT '')")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) { if(oldVersion < 2) {
        db.execSQL("ALTER TABLE goals ADD COLUMN category TEXT NOT NULL DEFAULT 'Cá nhân'")
        db.execSQL("ALTER TABLE goals ADD COLUMN description TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE goals ADD COLUMN unit TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE goals ADD COLUMN target REAL NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE events ADD COLUMN ai INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE events ADD COLUMN goal_id INTEGER REFERENCES goals(id) ON DELETE SET NULL")
        db.execSQL("CREATE TABLE IF NOT EXISTS metrics(id INTEGER PRIMARY KEY AUTOINCREMENT, goal_id INTEGER NOT NULL REFERENCES goals(id) ON DELETE CASCADE, date TEXT NOT NULL, amount REAL NOT NULL CHECK(amount>0), note TEXT NOT NULL DEFAULT '')")
    } }
    private fun <T> query(sql: String, args: Array<String>? = null, map: (Cursor)->T): List<T> = readableDatabase.rawQuery(sql,args).use { c -> buildList { while(c.moveToNext()) add(map(c)) } }
    private fun vals(vararg pairs: Pair<String,Any?>) = ContentValues().apply { for ((key,v) in pairs) when(v) { null -> putNull(key); is String -> put(key,v); is Int -> put(key,v); is Long -> put(key,v); is Double -> put(key,v); is Boolean -> put(key,if(v) 1 else 0); else -> error("Unsupported value") } }
    private fun save(table:String,id:Long?,v:ContentValues):Long { val db=writableDatabase; return if(id==null) db.insertOrThrow(table,null,v) else { db.update(table,v,"id=?",arrayOf(id.toString())); id } }
    private fun delete(table:String,id:Long) { writableDatabase.delete(table,"id=?",arrayOf(id.toString())) }
    fun goals() = query("SELECT id,name,created,due,category,description,unit,target FROM goals ORDER BY due,id") { PgtGoal(it.getLong(0),it.getString(1),it.getString(2),it.getString(3),it.getString(4),it.getString(5),it.getString(6),it.getDouble(7)) }
    fun goal(id:Long) = goals().firstOrNull { it.id==id }
    fun saveGoal(id:Long?,name:String,due:String) = save("goals",id, vals("name" to name,"due" to due).apply { if(id==null) put("created",PgtDates.today()) })
    fun saveGoalDetails(id:Long?,name:String,due:String,category:String,description:String,unit:String,target:Double):Long {
        require(target.isFinite() && target>=0 && target<=1e9 && (target==0.0 || unit.isNotBlank()))
        return save("goals",id,vals("name" to name,"due" to due,"category" to category,"description" to description,"unit" to unit,"target" to target).apply{if(id==null)put("created",PgtDates.today())})
    }
    fun metrics(goalId:Long) = query("SELECT id,date,amount,note FROM metrics WHERE goal_id=? ORDER BY date DESC,id DESC",arrayOf(goalId.toString())) { PgtMetric(it.getLong(0),it.getString(1),it.getDouble(2),it.getString(3)) }
    fun metricTotal(goalId:Long) = metrics(goalId).sumOf{it.amount}
    fun saveMetric(id:Long?,goalId:Long,date:String,amount:Double,note:String) {
        val g=requireNotNull(goal(goalId)); require(amount.isFinite() && amount>0 && amount<=1e9 && PgtDates.valid(date) && date>=g.created && date<=PgtDates.today())
        require(id==null || metrics(goalId).any{it.id==id})
        save("metrics",id,vals("goal_id" to goalId,"date" to date,"amount" to amount,"note" to note))
    }
    fun deleteMetric(id:Long) = delete("metrics",id)
    fun progressText(g:PgtGoal):String = if(g.target>0) "${PgtMeasure.number(metricTotal(g.id))} / ${PgtMeasure.number(g.target)} ${g.unit}" else "${tasks(g.id).count{it.done}} / ${tasks(g.id).size} công việc"
    fun deleteGoal(id:Long) = delete("goals",id)
    fun tasks(goalId:Long?=null) = query("SELECT id,goal_id,name,due,importance,done FROM tasks"+(if(goalId==null) "" else " WHERE goal_id=?")+" ORDER BY done,due,id",goalId?.let { arrayOf(it.toString()) }) { PgtTask(it.getLong(0),it.getLong(1),it.getString(2),it.getString(3),it.getInt(4),it.getInt(5)!=0) }
    fun saveTask(id:Long?,goalId:Long,name:String,due:String,importance:Int) = save("tasks",id,vals("goal_id" to goalId,"name" to name,"due" to due,"importance" to importance))
    fun setDone(id:Long,done:Boolean) { save("tasks",id,vals("done" to done)) }
    fun deleteTask(id:Long) = delete("tasks",id)
    fun journals(goalId:Long) = query("SELECT id,date,note FROM journals WHERE goal_id=? ORDER BY id DESC",arrayOf(goalId.toString())) { PgtJournal(it.getLong(0),it.getString(1),it.getString(2)) }
    fun addJournal(goalId:Long,note:String) = save("journals",null,vals("goal_id" to goalId,"date" to PgtDates.today(),"note" to note))
    fun deleteJournal(id:Long) = delete("journals",id)
    fun events() = query("SELECT id,name,date,start_min,end_min,weekly,task_id,ai,goal_id FROM events ORDER BY start_min,id") { PgtEvent(it.getLong(0),it.getString(1),it.getString(2),it.getInt(3),it.getInt(4),it.getInt(5)!=0,if(it.isNull(6)) null else it.getLong(6),it.getInt(7)!=0,if(it.isNull(8))null else it.getLong(8)) }
    fun onDate(e:PgtEvent,date:String) = e.date==date || (e.weekly && date>=e.date && PgtDates.days(e.date,date)%7==0)
    fun events(date:String) = events().filter { onDate(it,date) }
    fun conflict(candidate:PgtEvent):Boolean = events().any { e ->
        e.id!=candidate.id && candidate.start<e.end && e.start<candidate.end && when {
            e.weekly && candidate.weekly -> PgtDates.days(e.date,candidate.date)%7==0
            e.weekly -> onDate(e,candidate.date)
            candidate.weekly -> onDate(candidate,e.date)
            else -> e.date==candidate.date
        }
    }
    fun saveEvent(e:PgtEvent):Long? { require(e.name.isNotBlank() && PgtDates.valid(e.date) && e.start in 0..1439 && e.end in 1..1440 && e.start<e.end); if(conflict(e)) return null; return save("events",e.id.takeIf { it!=0L }, vals("name" to e.name,"date" to e.date,"start_min" to e.start,"end_min" to e.end,"weekly" to e.weekly,"task_id" to e.taskId,"ai" to e.ai,"goal_id" to e.goalId)) }
    fun deleteEvent(id:Long) = delete("events",id)
    fun goalEvents(goalId:Long):List<PgtEvent> { val ids=tasks(goalId).map{it.id}.toSet();return events().filter{it.goalId==goalId || it.taskId?.let{tid->tid in ids}==true} }
    fun deleteFutureAi(goalId:Long):Int {
        val ids=goalEvents(goalId).filter{it.ai&&!it.weekly&&it.date>=PgtDates.today()}.map{it.id};val db=writableDatabase;db.beginTransaction();try{ids.forEach{deleteEvent(it)};db.setTransactionSuccessful();return ids.size}finally{db.endTransaction()}
    }
    fun progress(g:PgtGoal):Int { if(g.target>0){val total=metricTotal(g.id);return if(total>=g.target)100 else (100*total/g.target).coerceIn(0.0,99.0).roundToInt()}; val t=tasks(g.id); return if(t.isEmpty()) 0 else (100.0*t.count{it.done}/t.size).roundToInt() }
    fun completed(g:PgtGoal):Boolean { if(g.target>0)return metricTotal(g.id)>=g.target; val t=tasks(g.id); return t.isNotEmpty() && t.all { it.done } }
    fun risk(g:PgtGoal,today:String=PgtDates.today()):Int {
        if(completed(g)) return 0
        if(today>g.due) return 100
        val total=PgtDates.days(g.created,g.due).coerceAtLeast(1)
        val expected=(100.0*PgtDates.days(g.created,today)/total).coerceIn(0.0,100.0)
        val lag=(expected-progress(g)).coerceAtLeast(0.0)
        val t=tasks(g.id); val overdue=t.count { !it.done && it.due<today }.toDouble()/t.size.coerceAtLeast(1)
        val last=maxOf(journals(g.id).firstOrNull()?.date ?: g.created,metrics(g.id).firstOrNull()?.date ?: g.created)
        val idle=(PgtDates.days(last,today).coerceAtLeast(0)/7.0).coerceAtMost(1.0)
        return (0.60*lag+25*overdue+15*idle).roundToInt().coerceIn(0,100)
    }
    fun riskLabel(score:Int)=when { score>=60 -> "Nguy cơ cao"; score>=30 -> "Có nguy cơ"; else -> "Đúng tiến độ" }
    fun priority(t:PgtTask):Int { val d=PgtDates.days(PgtDates.today(),t.due); val urgency=when {d<0->50;d==0->45;d<=2->35;d<=7->20;else->5}; return (urgency+10*t.importance+(goal(t.goalId)?.let{risk(it)/5} ?: 0)).coerceIn(0,100) }
    fun clear() { writableDatabase.apply { beginTransaction(); try { for(t in listOf("events","journals","metrics","tasks","goals")) delete(t,null,null); setTransactionSuccessful() } finally { endTransaction() } } }
    fun backup():String { val result=JSONObject().put("version",2); for(t in listOf("goals","tasks","events","journals","metrics")) { val rows=JSONArray(); readableDatabase.rawQuery("SELECT * FROM $t",null).use { c -> while(c.moveToNext()) { val obj=JSONObject(); for(i in 0 until c.columnCount) obj.put(c.getColumnName(i),if(c.isNull(i)) JSONObject.NULL else if(c.getType(i)==Cursor.FIELD_TYPE_INTEGER) c.getLong(i) else if(c.getType(i)==Cursor.FIELD_TYPE_FLOAT) c.getDouble(i) else c.getString(i)); rows.put(obj) } }; result.put(t,rows) }; return result.toString(2) }
    // Restore validated version-1 or version-2 backup. A failure rolls back the old data.
    fun restore(json: String) {
        val data = JSONObject(json)
        require(data.getInt("version") in 1..2) { "Phiên bản sao lưu không hỗ trợ" }
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (table in listOf("events", "journals", "metrics", "tasks", "goals")) db.delete(table,null,null)
            fun rows(table: String, insert: (JSONObject) -> ContentValues) {
                val arr = data.getJSONArray(table)
                require(arr.length() <= 20000) { "Tệp sao lưu quá lớn" }
                for (i in 0 until arr.length()) {
                    val row = arr.getJSONObject(i)
                    val id = row.getLong("id")
                    require(id > 0) { "ID không hợp lệ" }
                    db.insertOrThrow(table, null, insert(row).apply { put("id", id) })
                }
            }
            fun date(o: JSONObject, key: String): String = o.getString(key).also { require(PgtDates.valid(it)) { "Ngày không hợp lệ" } }
            fun name(o: JSONObject, key: String): String = o.getString(key).also { require(!o.isNull(key) && it.isNotBlank()) { "Nội dung trống" } }
            fun flag(o: JSONObject, key: String): Int = o.getInt(key).also { require(it in 0..1) { "Trạng thái không hợp lệ" } }
            rows("goals") { o ->
                val created=date(o,"created"); val due=date(o,"due"); require(due>=created)
                val target=o.optDouble("target",0.0); val unit=o.optString("unit", ""); require(target.isFinite() && target in 0.0..1e9 && (target==0.0 || unit.isNotBlank()))
                vals("name" to name(o,"name"),"created" to created,"due" to due,"category" to (o.optString("category","Cá nhân").takeIf{it in PgtMeasure.categories} ?: "Cá nhân"),"description" to o.optString("description",""),"unit" to unit,"target" to target)
            }
            rows("tasks") { o ->
                val gid=o.getLong("goal_id"); val g=requireNotNull(goal(gid)); val due=date(o,"due"); val imp=o.getInt("importance")
                require(due>=g.created && due<=g.due && imp in 1..3)
                vals("goal_id" to gid,"name" to name(o,"name"),"due" to due,"importance" to imp,"done" to flag(o,"done"))
            }
            rows("events") { o ->
                val start=o.getInt("start_min"); val end=o.getInt("end_min"); require(start in 0..1439 && end in 1..1440 && start<end)
                val e=PgtEvent(o.getLong("id"),name(o,"name"),date(o,"date"),start,end,flag(o,"weekly")==1,if(o.isNull("task_id")) null else o.getLong("task_id"))
                require(!conflict(e)) { "Bản sao có lịch trùng giờ" }
                vals("name" to e.name,"date" to e.date,"start_min" to e.start,"end_min" to e.end,"weekly" to e.weekly,"task_id" to e.taskId,"ai" to o.optInt("ai",0).also{require(it in 0..1)},"goal_id" to if(o.isNull("goal_id"))null else o.getLong("goal_id"))
            }
            rows("journals") { o -> vals("goal_id" to o.getLong("goal_id"),"date" to date(o,"date"),"note" to name(o,"note")) }
            if(data.getInt("version")>=2) rows("metrics") { o ->
                val gid=o.getLong("goal_id"); val g=requireNotNull(goal(gid)); val d=date(o,"date");val amount=o.getDouble("amount")
                require(amount.isFinite() && amount>0 && amount<=1e9 && d>=g.created && d<=PgtDates.today())
                vals("goal_id" to gid,"date" to d,"amount" to amount,"note" to o.optString("note",""))
            }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }
    fun editJournal(id:Long,note:String) { save("journals",id,vals("note" to note)) }

}
