package com.example.personalgoaltracker
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.*
class WeekDataActivity : PgtUiActivity() {
    private val store by lazy { PgtStore.get(this) }
    private var wide=false
    private var monday=PgtDates.monday(PgtDates.today())
    override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState); if(!PgtSession.ensure(this))return; setupUi(R.layout.activity_week_data);findViewById<Button>(R.id.pgtWeekAi).setOnClickListener{RoadmapUi.open(this,store)};findViewById<Button>(R.id.pgtWeekToday).setOnClickListener{monday=PgtDates.monday(PgtDates.today());render();findViewById<ScrollView>(R.id.pgtWeekScroll).smoothScrollTo(0,0)};findViewById<Button>(R.id.pgtWeekAdd).setOnClickListener{val today=PgtDates.today();PgtForms.event(this,store,if(PgtDates.monday(today)==monday)today else monday,null){render()}};wide=savedInstanceState?.getBoolean("wide") ?: false; findViewById<Button>(R.id.pgtWeekZoom).setOnClickListener{wide=!wide;render()};monday=PgtDates.monday((savedInstanceState?.getString("week") ?: intent.getStringExtra("date"))?.takeIf{PgtDates.valid(it)} ?: PgtDates.today());findViewById<Button>(R.id.pgtPrevWeek).setOnClickListener{monday=PgtDates.add(monday,-7);render()};findViewById<Button>(R.id.pgtNextWeek).setOnClickListener{monday=PgtDates.add(monday,7);render()};findViewById<Button>(R.id.pgtWeekMonth).setOnClickListener{startActivity(Intent(this,MonthActivity::class.java).putExtra("date",monday))};findViewById<Button>(R.id.pgtWeekOld).setOnClickListener { val today=PgtDates.today();startActivity(Intent(this,DayActivity::class.java).putExtra("date",if(PgtDates.monday(today)==monday)today else monday)) }}
    override fun onSaveInstanceState(outState:Bundle){outState.putString("week",monday);outState.putBoolean("wide",wide);super.onSaveInstanceState(outState)}
    override fun onResume(){super.onResume();if(!isFinishing && PgtSession.ensure(this))render()}
    private fun render() {
        findViewById<TextView>(R.id.pgtWeekTitle).text="${PgtDates.display(monday)} – ${PgtDates.display(PgtDates.add(monday,6))}"
        val grid=findViewById<LinearLayout>(R.id.pgtWeekGrid); grid.removeAllViews()
        val deadline=findViewById<LinearLayout>(R.id.pgtWeekDeadlines);deadline.removeAllViews();val last=PgtDates.add(monday,6)
        val due=store.goals().filter{!store.completed(it)&&it.due in monday..last}.map{Triple(it.name,it.due,it.id)}+store.tasks().filter{!it.done&&it.due in monday..last}.map{Triple(it.name,it.due,it.goalId)}
        deadline.addView(PgtVisual.label(this,"Deadline tuần · ${due.size}",14f,PgtVisual.ink,true));due.sortedBy{it.second}.forEach{(name,date,id)->deadline.addView(PgtVisual.action(this,"${PgtDates.display(date).take(5)} · $name"){startActivity(Intent(this,GoalDetailActivity::class.java).putExtra("goalId",id))})}
        val row=LinearLayout(this); grid.addView(row)
        val all=store.events(); val dates=(0..6).map{PgtDates.add(monday,it)}
        val first=minOf(5,all.filter{e->dates.any{store.onDate(e,it)}}.minOfOrNull{it.start/60} ?: 5)
        val hour=PgtVisual.dp(this,64); val headerHeight=PgtVisual.dp(this,76)
        val ruler=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        row.addView(ruler,LinearLayout.LayoutParams(PgtVisual.dp(this,44),-2))
        ruler.addView(PgtVisual.label(this,"GIỜ",11f,PgtVisual.muted,true).apply{gravity=Gravity.CENTER},LinearLayout.LayoutParams(-1,headerHeight))
        for(h in first..23) ruler.addView(PgtVisual.label(this,PgtDates.time(h*60),11f,PgtVisual.muted).apply{gravity=Gravity.TOP or Gravity.CENTER_HORIZONTAL},LinearLayout.LayoutParams(-1,hour))
        findViewById<Button>(R.id.pgtWeekZoom).text=if(wide) "7 ngày" else "Mở rộng"
        val width=if(wide) PgtVisual.dp(this,116) else ((resources.displayMetrics.widthPixels-PgtVisual.dp(this,44))/7).coerceAtLeast(PgtVisual.dp(this,40))
        dates.forEachIndexed { i,date ->
            val today=date==PgtDates.today()
            val weekend=i>=5
            val col=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
            row.addView(col,LinearLayout.LayoutParams(width,-2))
            val head=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER;background=PgtVisual.shape(if(today)0xFFE9F0FC.toInt() else if(weekend)0xFFF2F5FA.toInt() else 0xFFFFFFFF.toInt(),8f,c=this@WeekDataActivity)}
            col.addView(head,LinearLayout.LayoutParams(-1,headerHeight).apply{marginEnd=PgtVisual.dp(this@WeekDataActivity,2)})
            head.addView(PgtVisual.label(this,listOf("T2","T3","T4","T5","T6","T7","CN")[i],11f,PgtVisual.muted,true))
            head.addView(PgtVisual.label(this,date.takeLast(2),19f,if(today)PgtVisual.blue else PgtVisual.ink,true).apply{setOnClickListener{startActivity(Intent(this@WeekDataActivity,DayActivity::class.java).putExtra("date",date))}})
            head.addView(PgtVisual.action(this,if(wide) "+ Thêm" else "+"){PgtForms.event(this,store,date,null){render()}}.apply{minHeight=0;minimumHeight=0;setPadding(0,0,0,0);contentDescription="Thêm lịch ${PgtDates.display(date)}"},LinearLayout.LayoutParams(-1,PgtVisual.dp(this,32)))
            val frame=FrameLayout(this);col.addView(frame,LinearLayout.LayoutParams(-1,(24-first)*hour))
            for(h in first..23) {
                val slot=android.view.View(this).apply{
                    background=PgtVisual.shape(if(today)0xFFF0F5FF.toInt() else if(weekend)0xFFF7F9FC.toInt() else 0xFFFFFFFF.toInt(),0f,0xFFDCE4EF.toInt(),this@WeekDataActivity)
                    contentDescription="Thêm lịch ${PgtDates.display(date)} ${PgtDates.time(h*60)}"
                    setOnClickListener{PgtForms.event(this@WeekDataActivity,store,date,PgtEvent(0,"",date,h*60,(h+1)*60,false,null)){render()}}
                }
                frame.addView(slot,FrameLayout.LayoutParams(-1,hour).apply{topMargin=(h-first)*hour})
            }
            all.filter{store.onDate(it,date)}.forEach { e ->
                val linked=e.taskId!=null||e.goalId!=null;val bg=if(e.ai)0xFFEDE9FE.toInt() else if(linked)0xFFDCE9FF.toInt() else 0xFFDCFCE7.toInt(); val fg=if(e.ai)0xFF6D28D9.toInt() else if(linked)0xFF194A9C.toInt() else 0xFF166534.toInt()
                val v=PgtVisual.label(this,if(wide)"${PgtDates.time(e.start)}–${PgtDates.time(e.end)}\n${e.name}" else "${PgtDates.time(e.start)}\n${e.name}",if(wide)12f else 10f,fg,true).apply{
                    background=PgtVisual.shape(bg,7f,c=this@WeekDataActivity);setPadding(PgtVisual.dp(this@WeekDataActivity,5),PgtVisual.dp(this@WeekDataActivity,2),PgtVisual.dp(this@WeekDataActivity,3),0)
                    maxLines=4;ellipsize=android.text.TextUtils.TruncateAt.END
                    contentDescription="${e.name}, ${PgtDates.time(e.start)} đến ${PgtDates.time(e.end)}"
                    setOnClickListener{PgtForms.eventMenu(this@WeekDataActivity,store,date,e){render()}}
                }
                frame.addView(v,FrameLayout.LayoutParams(-1,((e.end-e.start)*hour/60).coerceAtLeast(1)).apply{topMargin=(e.start-first*60)*hour/60;leftMargin=2;rightMargin=2})
            }
        }
    }
}
