package com.example.personalgoaltracker

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class GoalsActivity : AppCompatActivity() {
    private val store by lazy { PgtStore.get(this) }
    private lateinit var container: LinearLayout
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if(!PgtSession.ensure(this))return
        supportActionBar?.hide()
        window.statusBarColor = Color.rgb(242,245,250)
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        setContentView(R.layout.activity_goals)
        val input=findViewById<EditText>(R.id.edtGoal)
        container=findViewById(R.id.goalContainer)
        val add=findViewById<View>(R.id.btnAddGoal)
        add.setOnClickListener {
            val name=input.text.toString().trim()
            
            PgtForms.goal(this,store,null,name){ input.text.clear(); render() }
        }
        PgtNavigation.bind(this,"goals")
        val search=findViewById<EditText>(R.id.pgtGoalSearch)
        val filter=findViewById<Spinner>(R.id.pgtGoalFilter)
        filter.adapter=ArrayAdapter(this,android.R.layout.simple_spinner_dropdown_item,listOf("Tất cả mục tiêu","Đang thực hiện","Đã hoàn thành","Có nguy cơ trễ"))
        search.addTextChangedListener(object:android.text.TextWatcher {
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int) {}
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int) { render() }
            override fun afterTextChanged(s:android.text.Editable?) {}
        })
        filter.onItemSelectedListener=object:AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent:AdapterView<*>?,view:View?,position:Int,id:Long){render()}
            override fun onNothingSelected(parent:AdapterView<*>?){}
        }
        val categories=findViewById<Spinner>(R.id.pgtCategoryFilter)
        val horizons=findViewById<Spinner>(R.id.pgtHorizonFilter)
        categories.adapter=ArrayAdapter(this,android.R.layout.simple_spinner_dropdown_item,listOf("Mọi nhóm")+PgtMeasure.categories)
        horizons.adapter=ArrayAdapter(this,android.R.layout.simple_spinner_dropdown_item,listOf("Mọi thời hạn","Ngắn hạn","Trung hạn","Dài hạn"))
        listOf(categories,horizons).forEach{it.onItemSelectedListener=object:AdapterView.OnItemSelectedListener{override fun onNothingSelected(parent:AdapterView<*>?){};override fun onItemSelected(parent:AdapterView<*>?,view:View?,position:Int,id:Long){render()}}}
        // Quick links
        val stats=findOptional("btnOpenStats"); val settings=findOptional("btnOpenSettings")
        stats?.setOnClickListener { startActivity(Intent(this,StatsActivity::class.java)) }
        settings?.setOnClickListener { startActivity(Intent(this,SettingsActivity::class.java)) }
        add.setOnLongClickListener { AlertDialog.Builder(this).setTitle("Công cụ").setItems(arrayOf("Thống kê","Cài đặt","Lịch ngày","Lịch tháng")){_,i->startActivity(Intent(this,listOf(StatsActivity::class.java,SettingsActivity::class.java,DayActivity::class.java,MonthActivity::class.java)[i]))}.show(); true }
    }
    private fun findOptional(name:String):View? { val id=resources.getIdentifier(name,"id",packageName); return if(id==0) null else findViewById<View>(id) }
    override fun onResume(){ super.onResume(); if(!isFinishing && PgtSession.ensure(this))render() }
    private fun render() {
        container.removeAllViews()
        val query=findViewById<EditText>(R.id.pgtGoalSearch).text.toString().trim()
        val selected=findViewById<Spinner>(R.id.pgtGoalFilter).selectedItemPosition
        val all=store.goals();val cat=findViewById<Spinner>(R.id.pgtCategoryFilter).selectedItemPosition;val horizon=findViewById<Spinner>(R.id.pgtHorizonFilter).selectedItemPosition
        findViewById<TextView>(R.id.pgtGoalSummary).text="${all.count{!store.completed(it)}} đang thực hiện   •   ${all.count{store.completed(it)}} hoàn thành"
        val goals = all.filter { g -> (cat<=0 || g.category==PgtMeasure.categories.getOrNull(cat-1)) && (horizon<=0 || PgtMeasure.horizon(g)==listOf("Ngắn hạn","Trung hạn","Dài hạn").getOrNull(horizon-1)) && (g.name.contains(query,ignoreCase=true)||g.description.contains(query,ignoreCase=true)) && when(selected) {
            1 -> !store.completed(g)
            2 -> store.completed(g)
            3 -> !store.completed(g) && store.risk(g)>=30
            else -> true
        } }
        if(goals.isEmpty()) container.addView(PgtVisual.card(this).apply {
            addView(PgtVisual.label(this@GoalsActivity,"Không có mục tiêu phù hợp",18f,bold=true))
            addView(PgtVisual.label(this@GoalsActivity,"Thử đổi bộ lọc hoặc tạo một mục tiêu mới.",14f,PgtVisual.muted))
        })
        goals.forEach { g ->
            val progress=store.progress(g); val risk=store.risk(g)
            val color=if(store.completed(g)) 0xFF15803D.toInt() else if(risk>=60) 0xFFB91C1C.toInt() else if(risk>=30) 0xFFB45309.toInt() else PgtVisual.blue
            fun open() { startActivity(Intent(this,GoalDetailActivity::class.java).putExtra("goalId",g.id)) }
            fun menu() { AlertDialog.Builder(this).setTitle(g.name).setItems(arrayOf("Sửa mục tiêu","Xóa mục tiêu")){_,i->if(i==0) PgtForms.goal(this,store,g){render()} else PgtForms.confirm(this,"Xóa mục tiêu cùng công việc và nhật ký?"){store.deleteGoal(g.id);render()} }.show() }
            val card=PgtVisual.card(this)
            val header=LinearLayout(this).apply { gravity=android.view.Gravity.CENTER_VERTICAL }
            header.addView(PgtVisual.label(this,g.name,18f,bold=true),LinearLayout.LayoutParams(0,-2,1f))
            header.addView(PgtVisual.action(this,"⋯"){menu()}.apply{contentDescription="Sửa hoặc xóa ${g.name}"},LinearLayout.LayoutParams(PgtVisual.dp(this,48),-2))
            val chip=PgtVisual.label(this,"${PgtMeasure.icon(g.category)}  ${g.category.uppercase(java.util.Locale.ROOT)}   ·   ${PgtMeasure.horizon(g)}",12f,PgtMeasure.color(g.category),true).apply{background=PgtVisual.shape(0xFFF1F5F9.toInt(),8f,c=this@GoalsActivity);setPadding(PgtVisual.dp(this@GoalsActivity,10),PgtVisual.dp(this@GoalsActivity,6),PgtVisual.dp(this@GoalsActivity,10),PgtVisual.dp(this@GoalsActivity,6))}
            card.addView(chip,LinearLayout.LayoutParams(-2,-2))
            card.addView(header)
            if(g.description.isNotBlank())card.addView(PgtVisual.label(this,g.description,13f,PgtVisual.muted).apply{maxLines=2;ellipsize=android.text.TextUtils.TruncateAt.END})
            val remaining=PgtDates.days(PgtDates.today(),g.due)
            card.addView(PgtVisual.label(this,"${PgtDates.display(g.due)}  ·  ${if(remaining<0)"Quá hạn ${-remaining} ngày" else if(remaining==0)"Hôm nay" else "Còn $remaining ngày"}",13f,PgtVisual.muted))
            card.addView(PgtVisual.label(this,store.progressText(g),16f,PgtVisual.ink,true))
            card.addView(PgtVisual.label(this,"$progress% hoàn thành · ${store.riskLabel(risk)}",13f,color,true))
            card.addView(PgtVisual.bar(this,progress,color))
            val actions=LinearLayout(this)
            actions.addView(PgtVisual.action(this,"Chi tiết ›"){open()},LinearLayout.LayoutParams(0,-2,1f))
            actions.addView(PgtVisual.action(this,if(g.target>0)"+ Tiến độ" else "Sửa"){if(g.target>0)PgtForms.metric(this,store,g,null){render()} else PgtForms.goal(this,store,g){render()}},LinearLayout.LayoutParams(0,-2,1f).apply{marginStart=PgtVisual.dp(this@GoalsActivity,8)})
            card.addView(actions)
            card.setOnClickListener{open()};card.setOnLongClickListener{menu();true}
            container.addView(card)
        }
    }
}
