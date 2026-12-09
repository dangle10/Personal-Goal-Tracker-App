package com.example.personalgoaltracker

import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.TextView

class StatsActivity : PgtUiActivity() {
    private val store by lazy { PgtStore.get(this) }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if(!PgtSession.ensure(this)) return
        setupUi(R.layout.activity_stats)
    }
    override fun onResume() {
        super.onResume()
        if(isFinishing || !PgtSession.ensure(this)) return
        val all=store.goals(); val done=all.count{store.completed(it)}
        findViewById<TextView>(R.id.pgtActive).text="${all.size-done} mục tiêu đang thực hiện"
        findViewById<TextView>(R.id.pgtDone).text="$done mục tiêu hoàn thành"
        findViewById<TextView>(R.id.pgtRisk).text="${all.count{!store.completed(it) && store.risk(it)>=30}} mục tiêu có nguy cơ trễ"
        val list=findViewById<LinearLayout>(R.id.pgtStatsGoals); list.removeAllViews()
        if(all.isEmpty()) list.addView(PgtVisual.label(this,"Chưa có mục tiêu",14f,PgtVisual.muted))
        if(all.isNotEmpty()){
            val summary=PgtVisual.card(this);summary.addView(PgtVisual.label(this,"Theo nhóm mục tiêu",18f,bold=true));all.groupBy{it.category}.forEach{(category,items)->val n=items.count{store.completed(it)};summary.addView(PgtVisual.label(this,"${PgtMeasure.icon(category)} $category · $n/${items.size} hoàn thành",13f,PgtMeasure.color(category),true));summary.addView(PgtVisual.bar(this,100*n/items.size,PgtMeasure.color(category)))};list.addView(summary)
        }
        all.forEach { g ->
            val risk=store.risk(g); val progress=store.progress(g)
            val color=when { store.completed(g)->0xFF15803D.toInt(); risk>=60->0xFFB91C1C.toInt(); risk>=30->0xFFB45309.toInt(); else->PgtVisual.blue }
            val row=PgtVisual.card(this)
            row.addView(PgtVisual.label(this,"${g.category} · ${PgtMeasure.horizon(g)}",12f,PgtVisual.muted));row.addView(PgtVisual.label(this,g.name,16f,bold=true));row.addView(PgtVisual.label(this,store.progressText(g),15f,PgtVisual.blue,true))
            row.addView(PgtVisual.label(this,"$progress% hoàn thành · ${store.riskLabel(risk)}",13f,color))
            row.addView(PgtVisual.bar(this,progress,color))
            row.setOnClickListener{startActivity(Intent(this,GoalDetailActivity::class.java).putExtra("goalId",g.id))}
            list.addView(row)
        }
        val p=findViewById<LinearLayout>(R.id.pgtPriority);p.removeAllViews()
        val tasks=store.tasks().filter{!it.done}.sortedByDescending{store.priority(it)}
        if(tasks.isEmpty()) p.addView(PgtVisual.label(this,"Không có công việc cần ưu tiên",14f,PgtVisual.muted))
        tasks.forEachIndexed { index,t ->
            val score=store.priority(t);val row=PgtVisual.card(this)
            row.addView(PgtVisual.label(this,"${index+1}. ${t.name}",15f,bold=true))
            row.addView(PgtVisual.label(this,"Ưu tiên $score/100 · Hạn ${PgtDates.display(t.due)}",13f,PgtVisual.muted))
            row.addView(PgtVisual.bar(this,score,if(score>=80)0xFFB91C1C.toInt() else PgtVisual.blue))
            row.setOnClickListener{startActivity(Intent(this,GoalDetailActivity::class.java).putExtra("goalId",t.goalId))}
            p.addView(row)
        }
    }
}
