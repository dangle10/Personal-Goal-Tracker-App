package com.example.personalgoaltracker
import android.os.Bundle
import android.content.Intent
import android.widget.*
import android.view.View

class NoticeActivity:PgtUiActivity(){
 private val store by lazy{PgtStore.get(this)}
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);if(!PgtSession.ensure(this))return;setupUi(R.layout.activity_notices)}
 override fun onResume(){super.onResume();if(isFinishing||!PgtSession.ensure(this))return;render()}
 private fun render(){
  val list=findViewById<LinearLayout>(R.id.pgtNoticeList);list.removeAllViews();val today=PgtDates.today();val week=PgtDates.add(today,7)
  fun section(title:String){list.addView(PgtVisual.label(this,title,19f,bold=true).apply{setPadding(0,12,0,12)})}
  fun item(title:String,body:String,color:Int,open:()->Unit){val card=PgtVisual.card(this);card.addView(PgtVisual.label(this,title,16f,color,true));card.addView(PgtVisual.label(this,body,14f,PgtVisual.muted));card.addView(PgtVisual.action(this,"Xem chi tiết ›",open));list.addView(card)}
  section("Đến hạn & quá hạn");val tasks=store.tasks().filter{!it.done&&it.due<=week}.sortedBy{it.due};val goals=store.goals().filter{!store.completed(it)&&it.due<=week}.sortedBy{it.due}
  fun goal(id:Long){startActivity(Intent(this,GoalDetailActivity::class.java).putExtra("goalId",id))}
  fun due(d:String)=if(d<today)"Quá hạn ${PgtDates.days(d,today)} ngày" else if(d==today)"Đến hạn hôm nay" else "Còn ${PgtDates.days(today,d)} ngày"
  if(tasks.isEmpty()&&goals.isEmpty())list.addView(PgtVisual.label(this,"Không có deadline trong 7 ngày tới",14f,PgtVisual.muted))
  goals.forEach{g->item(g.name,"Mục tiêu · ${due(g.due)} · ${PgtDates.display(g.due)}",if(g.due<=today)0xFFB91C1C.toInt() else PgtVisual.blue){goal(g.id)}}
  tasks.forEach{t->item(t.name,"Công việc · ${due(t.due)} · ${PgtDates.display(t.due)}",if(t.due<=today)0xFFB91C1C.toInt() else PgtVisual.blue){goal(t.goalId)}}
  section("Lịch hôm nay");val events=store.events(today);if(events.isEmpty())list.addView(PgtVisual.label(this,"Chưa có lịch hôm nay",14f,PgtVisual.muted));events.forEach{e->item(e.name,"${PgtDates.time(e.start)} – ${PgtDates.time(e.end)}",PgtVisual.blue){startActivity(Intent(this,DayActivity::class.java).putExtra("date",today))}}
  section("Cảnh báo tiến độ");val risky=store.goals().filter{!store.completed(it)&&store.risk(it)>=30};if(risky.isEmpty())list.addView(PgtVisual.label(this,"Không có cảnh báo",14f,PgtVisual.muted));risky.forEach{g->item(g.name,"${store.riskLabel(store.risk(g))} · ${store.risk(g)}/100",0xFFB45309.toInt()){goal(g.id)}}
  list.addView(PgtVisual.action(this,"Cài đặt thông báo"){startActivity(Intent(this,SettingsActivity::class.java))})
 }
}
