package com.example.personalgoaltracker

import android.os.Bundle
import android.content.Intent
import android.view.View
import android.widget.*
import androidx.appcompat.app.AlertDialog

class GoalDetailActivity : PgtUiActivity() {
    private val store by lazy { PgtStore.get(this) }
    private var goalId=0L
    override fun onCreate(savedInstanceState:Bundle?) { super.onCreate(savedInstanceState); if(!PgtSession.ensure(this))return; setupUi(R.layout.activity_goal_detail); goalId=intent.getLongExtra("goalId",0); if(goalId==0L) goalId=store.goals().firstOrNull()?.id ?: 0L
        if(store.goal(goalId)==null){ Toast.makeText(this,"Hãy tạo mục tiêu trước",Toast.LENGTH_SHORT).show();finish();return }
        findViewById<Button>(R.id.pgtEditGoal).setOnClickListener { store.goal(goalId)?.let { PgtForms.goal(this,store,it){render()} } }
        findViewById<Button>(R.id.pgtDeleteGoal).setOnClickListener { PgtForms.confirm(this,"Xóa mục tiêu, công việc và nhật ký?"){store.deleteGoal(goalId);finish()} }
        findViewById<Button>(R.id.pgtUiAddTask).setOnClickListener { store.goal(goalId)?.let { PgtForms.task(this,store,it,null){render()} } }
        val journal=findViewById<EditText>(R.id.pgtUiJournal)
        findViewById<Button>(R.id.pgtUiSaveJournal).setOnClickListener { val n=journal.text.toString().trim(); if(n.isBlank()) journal.error="Nhập nhật ký" else {store.addJournal(goalId,n);journal.text.clear();render()} }
        findViewById<View>(R.id.pgtGoalRoadmap).setOnClickListener{RoadmapUi.open(this,store,goalId)}
        navigate(R.id.pgtGoalStats,StatsActivity::class.java); navigate(R.id.pgtGoalSettings,SettingsActivity::class.java)
    }
    override fun onResume(){super.onResume(); if(!isFinishing && PgtSession.ensure(this))render()}
    private fun render(){ val g=store.goal(goalId) ?: return; val risk=store.risk(g); findViewById<TextView>(R.id.pgtGoalTitle).text=g.name; findViewById<TextView>(R.id.pgtGoalDue).text="Hạn: ${PgtDates.display(g.due)} · ${store.riskLabel(risk)} ($risk/100)"; findViewById<TextView>(R.id.pgtGoalProgress).text="Tiến độ ${store.progress(g)}%"; findViewById<ProgressBar>(R.id.pgtGoalBar).progress=store.progress(g)
        findViewById<TextView>(R.id.pgtGoalMeta).text="${g.category} · ${PgtMeasure.horizon(g)}"
        findViewById<TextView>(R.id.pgtGoalDescription).text=g.description
        val metrics=findViewById<LinearLayout>(R.id.pgtMetricPanel);metrics.removeAllViews();metrics.visibility=if(g.target>0)View.VISIBLE else View.GONE
        if(g.target>0){
            metrics.addView(PgtVisual.label(this,"Tiến độ định lượng",19f,bold=true));metrics.addView(PgtVisual.label(this,store.progressText(g),24f,PgtVisual.blue,true));metrics.addView(PgtVisual.bar(this,store.progress(g)))
            metrics.addView(PgtVisual.action(this,"+ Ghi nhận tiến độ"){PgtForms.metric(this,store,g,null){render()}})
            val recent=(6 downTo 0).map{d->PgtDates.add(PgtDates.today(),-d)};val entries=store.metrics(g.id);val sums=recent.map{date->entries.filter{it.date==date}.sumOf{it.amount}};val max=sums.maxOrNull()?.coerceAtLeast(0.001) ?: 1.0
            metrics.addView(PgtVisual.label(this,"7 ngày gần nhất · ${g.unit}",13f,PgtVisual.muted,true))
            recent.forEachIndexed{i,date->metrics.addView(PgtVisual.label(this,"${PgtDates.display(date).take(5)} · ${PgtMeasure.number(sums[i])} ${g.unit}",12f));metrics.addView(PgtVisual.bar(this,(100*sums[i]/max).toInt(),0xFF0F766E.toInt()))}
            metrics.addView(PgtVisual.label(this,"Lịch sử ghi nhận",15f,bold=true))
            entries.forEach{m->val item=PgtVisual.card(this);item.addView(PgtVisual.label(this,"+${PgtMeasure.number(m.amount)} ${g.unit} · ${PgtDates.display(m.date)}",15f,bold=true));if(m.note.isNotBlank())item.addView(PgtVisual.label(this,m.note,13f,PgtVisual.muted));val actions=LinearLayout(this);actions.addView(PgtVisual.action(this,"Sửa"){PgtForms.metric(this,store,g,m){render()}},LinearLayout.LayoutParams(0,-2,1f));actions.addView(PgtVisual.action(this,"Xóa"){PgtForms.confirm(this,"Xóa lần ghi nhận này?"){store.deleteMetric(m.id);render()}},LinearLayout.LayoutParams(0,-2,1f));item.addView(actions);metrics.addView(item)}
        }
        val schedule=findViewById<LinearLayout>(R.id.pgtGoalSchedule);schedule.removeAllViews();schedule.addView(PgtVisual.label(this,"Lịch thực hiện mục tiêu",18f,bold=true))
        val today=PgtDates.today();val upcoming=store.goalEvents(g.id).flatMap{e->(0..29).map{PgtDates.add(today,it)}.filter{store.onDate(e,it)}.map{it to e}}.sortedWith(compareBy<Pair<String,PgtEvent>>{it.first}.thenBy{it.second.start})
        if(upcoming.isEmpty())schedule.addView(PgtVisual.label(this,"Chưa có lịch trong 30 ngày tới",13f,PgtVisual.muted))
        upcoming.take(6).forEach{(date,e)->schedule.addView(PgtVisual.action(this,"${PgtDates.display(date).take(5)} · ${PgtDates.time(e.start)} · ${e.name}${if(e.ai)" · AI" else ""}"){startActivity(Intent(this,DayActivity::class.java).putExtra("date",date))})}
        if(upcoming.size>6)schedule.addView(PgtVisual.label(this,"Còn ${upcoming.size-6} buổi trong 30 ngày tới",13f,PgtVisual.muted))
        schedule.addView(PgtVisual.action(this,"+ Thêm lịch cho mục tiêu"){PgtForms.event(this,store,today,PgtEvent(0,g.name,today,540,600,false,null,false,g.id)){render()}})
        if(store.goalEvents(g.id).any{it.ai&&!it.weekly&&it.date>=today})schedule.addView(PgtVisual.action(this,"Xóa lịch AI từ hôm nay"){PgtForms.confirm(this,"Xóa các lịch AI không lặp từ hôm nay của mục tiêu này? Lịch thủ công và tiến độ được giữ nguyên."){store.deleteFutureAi(g.id);render()}})
        val tasks=findViewById<LinearLayout>(R.id.pgtTasks); tasks.removeAllViews(); val all=store.tasks(g.id).sortedWith(compareBy<PgtTask>{it.done}.thenByDescending{store.priority(it)}); if(all.isEmpty())tasks.addView(PgtForms.label(this,"Chưa có công việc")); all.forEach { t -> val cb=CheckBox(this).apply { text="${t.name}\n${PgtDates.display(t.due)} · Ưu tiên ${store.priority(t)}/100\n"; setTextColor(android.graphics.Color.rgb(23,43,77)); isChecked=t.done; setOnCheckedChangeListener { _,checked -> store.setDone(t.id,checked); render() }; setOnLongClickListener { AlertDialog.Builder(this@GoalDetailActivity).setTitle(t.name).setItems(arrayOf("Lên lịch thực hiện","Sửa","Xóa")){_,i->when(i){0->PgtForms.event(this@GoalDetailActivity,store,PgtDates.today(),PgtEvent(0,t.name,PgtDates.today(),540,600,false,t.id)){render()};1->PgtForms.task(this@GoalDetailActivity,store,g,t){render()};else->PgtForms.confirm(this@GoalDetailActivity,"Xóa công việc?"){store.deleteTask(t.id);render()}} }.show(); true } }; val row=PgtVisual.card(this); row.addView(cb); row.addView(PgtVisual.action(this,"Lên lịch / Sửa / Xóa") { cb.performLongClick() }); tasks.addView(row) }
        val journals=findViewById<LinearLayout>(R.id.pgtJournals); journals.removeAllViews(); store.journals(g.id).forEach { j -> journals.addView(PgtForms.label(this,"${PgtDates.display(j.date)} · ${j.note}").apply { setOnLongClickListener { AlertDialog.Builder(this@GoalDetailActivity).setTitle("Nhật ký").setItems(arrayOf("Sửa","Xóa")){_,i->
                    if(i==0){val edit=EditText(this@GoalDetailActivity).apply{setText(j.note)};val d=AlertDialog.Builder(this@GoalDetailActivity).setTitle("Sửa nhật ký").setView(edit).setNegativeButton("Hủy",null).setPositiveButton("Lưu",null).create();d.setOnShowListener{d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{val n=edit.text.toString().trim();if(n.isBlank())edit.error="Nhập nhật ký" else{store.editJournal(j.id,n);d.dismiss();render()}}};d.show()}
                    else PgtForms.confirm(this@GoalDetailActivity,"Xóa nhật ký?"){store.deleteJournal(j.id);render()}
                }.show();true } }) }
    }
}
