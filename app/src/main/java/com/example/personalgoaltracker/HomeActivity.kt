package com.example.personalgoaltracker

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.ProgressBar
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.Calendar

class HomeActivity : AppCompatActivity() {
    private val store by lazy { PgtStore.get(this) }
    private var currentGoal: PgtGoal? = null
    private var nextEvent: PgtEvent? = null
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        if(!PgtSession.ensure(this))return
        supportActionBar?.hide()
        window.statusBarColor=Color.rgb(242,245,250)
        window.decorView.systemUiVisibility=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        setContentView(R.layout.activity_home)
        findViewById<View>(R.id.btnSettings).setOnClickListener { startActivity(Intent(this,SettingsActivity::class.java)) }
        findViewById<View>(R.id.btnStats).setOnClickListener { startActivity(Intent(this,StatsActivity::class.java)) }
        findViewById<View>(R.id.btnViewWeek).setOnClickListener { openCalendar() }
        findViewById<View>(R.id.quickCalendar).setOnClickListener { openCalendar() }
        findViewById<View>(R.id.btnNextActivity).setOnClickListener { val e=nextEvent; if(e==null) startActivity(Intent(this,DayActivity::class.java)) else AlertDialog.Builder(this).setTitle(e.name).setMessage("${PgtDates.time(e.start)} – ${PgtDates.time(e.end)}").setPositiveButton("Đóng",null).setNeutralButton("Xem lịch"){_,_->startActivity(Intent(this,DayActivity::class.java))}.show() }
        findViewById<View>(R.id.btnAskAI).setOnClickListener { openAI() }
        findViewById<View>(R.id.btnAllGoals).setOnClickListener { openGoals() }
        findViewById<View>(R.id.quickGoals).setOnClickListener { openGoals() }
        findViewById<View>(R.id.goalCard).setOnClickListener { val g=currentGoal; if(g==null) openGoals() else startActivity(Intent(this,GoalDetailActivity::class.java).putExtra("goalId",g.id)) }
        findViewById<View>(R.id.pgtHomeNotices).setOnClickListener{startActivity(Intent(this,NoticeActivity::class.java))}
        PgtNavigation.bind(this,"home")
        PgtReminder.start(this)
    }
    override fun onResume(){super.onResume();if(!isFinishing && PgtSession.ensure(this))refresh()}
    private fun refresh(){findViewById<TextView>(R.id.tvWelcome).text="Xin chào, ${PgtSession.account(this)?.name ?: "bạn"}!";findViewById<TextView>(R.id.tvTodayDate).text=SimpleDateFormat("EEEE, dd 'tháng' MM",Locale("vi","VN")).format(Date()); val today=PgtDates.today();val events=store.events(today);val now=Calendar.getInstance();val minutes=now.get(Calendar.HOUR_OF_DAY)*60+now.get(Calendar.MINUTE);findViewById<TextView>(R.id.homeTodayCount).text="${events.size} hoạt động";nextEvent=events.firstOrNull{it.end>minutes};currentGoal=store.goals().filter{!store.completed(it)}.maxByOrNull{store.risk(it)} ?: store.goals().firstOrNull(); renderCardData();drawTodayTimeline(events);findViewById<android.widget.Button>(R.id.pgtHomeNotices).text="Thông báo & deadline · ${store.tasks().count{!it.done&&it.due<=PgtDates.add(today,7)}+store.goals().count{!store.completed(it)&&it.due<=PgtDates.add(today,7)}} sắp đến hạn / quá hạn"}
    private fun openCalendar(){startActivity(Intent(this,WeekDataActivity::class.java))}
    private fun openGoals(){startActivity(Intent(this,GoalsActivity::class.java))}
    private fun openAI(){startActivity(Intent(this,AiAssistantActivity::class.java))}
    private fun dp(n:Int)=PgtForms.dp(this,n)
    private fun renderCardData(){
        val g=currentGoal;val e=nextEvent
        val goals=store.goals(); val done=goals.count{store.completed(it)}
        findViewById<TextView>(R.id.homeActiveCount).text=(goals.size-done).toString()
        findViewById<TextView>(R.id.homeDoneCount).text=done.toString()
        findViewById<TextView>(R.id.homeRiskCount).text=goals.count{!store.completed(it) && store.risk(it)>=30}.toString()
        findViewById<TextView>(R.id.tvPgtGoalName).text=g?.name ?: "Chưa có mục tiêu"
        findViewById<TextView>(R.id.tvPgtGoalDue).text=g?.let{"Hạn: ${PgtDates.display(it.due)} · ${store.riskLabel(store.risk(it))}"} ?: "Chưa đặt hạn"
        val progress=g?.let{store.progress(it)} ?: 0
        findViewById<TextView>(R.id.tvPgtGoalProgress).text="$progress%"
        findViewById<ProgressBar>(R.id.homeGoalProgress).progress=progress
        findViewById<TextView>(R.id.tvPgtNextName).text=e?.name ?: "Không còn hoạt động hôm nay"
        findViewById<TextView>(R.id.tvPgtNextTime).text=e?.let{"${PgtDates.time(it.start)} – ${PgtDates.time(it.end)}"} ?: "Chạm để mở lịch ngày"
    }
    private fun drawTodayTimeline(events:List<PgtEvent>){
        val container=findViewById<LinearLayout>(R.id.todayTimeline);container.removeAllViews()
        if(events.isEmpty()){container.addView(PgtForms.label(this,"Chưa có lịch hôm nay. Chạm để thêm.").apply{setOnClickListener{startActivity(Intent(this@HomeActivity,DayActivity::class.java))}});return}
        events.forEach { e ->
            val row=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;setPadding(dp(2),dp(7),dp(2),dp(7));isClickable=true;isFocusable=true}
            row.addView(TextView(this).apply{text=PgtDates.time(e.start);textSize=12f;setTextColor(Color.rgb(98,115,138));gravity=Gravity.CENTER_VERTICAL},LinearLayout.LayoutParams(dp(48),dp(41)))
            row.addView(View(this).apply{setBackgroundColor(Color.rgb(96,165,250))},LinearLayout.LayoutParams(dp(3),dp(39)))
            val details=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(11),0,0,0);gravity=Gravity.CENTER_VERTICAL}
            details.addView(TextView(this).apply{text=e.name;textSize=14f;setTextColor(Color.rgb(23,43,77))})
            details.addView(TextView(this).apply{text="${e.end-e.start} phút";textSize=11f;setTextColor(Color.rgb(98,115,138))})
            row.addView(details,LinearLayout.LayoutParams(0,-2,1f))
            row.addView(TextView(this).apply{text="›";textSize=23f;gravity=Gravity.CENTER;setTextColor(Color.rgb(148,163,184))},LinearLayout.LayoutParams(dp(24),dp(41)))
            row.setOnClickListener{PgtForms.eventMenu(this,store,PgtDates.today(),e){refresh()}}
            container.addView(row)
        }
    }
}
