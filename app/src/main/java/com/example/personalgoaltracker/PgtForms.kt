package com.example.personalgoaltracker

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.graphics.Color
import android.view.View
import android.widget.*
import androidx.appcompat.app.AlertDialog

object PgtForms {
    fun dp(c:Context,n:Int)=(n*c.resources.displayMetrics.density).toInt()
    fun label(c:Context,s:String,size:Float=15f)=TextView(c).apply { text=s; textSize=size; setTextColor(Color.rgb(23,43,77)); setPadding(dp(c,4),dp(c,9),dp(c,4),dp(c,9)) }
    fun datePicker(c:Context,current:String,change:(String)->Unit) { val d=PgtDates.cal(current); DatePickerDialog(c,{_,y,m,day->change(String.format(java.util.Locale.US,"%04d-%02d-%02d",y,m+1,day))},d.get(java.util.Calendar.YEAR),d.get(java.util.Calendar.MONTH),d.get(java.util.Calendar.DAY_OF_MONTH)).show() }
    private fun box(c:Context)=LinearLayout(c).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(c,20),dp(c,8),dp(c,20),dp(c,8)) }
    private fun field(c:Context,b:LinearLayout,hint:String,value:String):EditText=EditText(c).apply { this.hint=hint; setText(value); setSingleLine(); setPadding(dp(c,12),dp(c,10),dp(c,12),dp(c,10)); setBackgroundResource(R.drawable.pgt_input); b.addView(this,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(c,8)}) }
    private fun timeField(c:Context,b:LinearLayout,hint:String,value:Int):EditText=field(c,b,hint,PgtDates.time(value)).apply {
        isFocusable=false
        setOnClickListener { val current=PgtDates.minutes(text.toString()) ?: value; TimePickerDialog(c,{_,h,m->setText(PgtDates.time(h*60+m))},(current/60).coerceAtMost(23),current%60,true).show() }
    }
    private fun dateField(c:Context,b:LinearLayout,value:String):EditText=field(c,b,"YYYY-MM-DD",value).apply { isFocusable=false; setOnClickListener { datePicker(c,text.toString()){setText(it)} } }
    private fun dialog(c:Context,title:String,b:LinearLayout,save:()->String?) { val d=AlertDialog.Builder(c).setTitle(title).setView(ScrollView(c).apply{addView(b)}).setNegativeButton("Hủy",null).setPositiveButton("Lưu",null).create(); d.setOnShowListener { d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener { val error=save(); if(error==null) d.dismiss() else Toast.makeText(c,error,Toast.LENGTH_LONG).show() } }; d.show() }
    fun goal(c:Context,store:PgtStore,g:PgtGoal?,initial:String="",changed:()->Unit) {
        val b=box(c)
        b.addView(label(c,"1 · Thông tin mục tiêu")); val name=field(c,b,"Tên mục tiêu",g?.name ?: initial)
        val desc=field(c,b,"Mô tả / lý do thực hiện",g?.description ?: "").apply{setSingleLine(false);minLines=2}
        b.addView(label(c,"Nhóm mục tiêu"));val categories=PgtMeasure.categories
        val category=Spinner(c).apply{adapter=ArrayAdapter(c,android.R.layout.simple_spinner_dropdown_item,categories);setSelection(categories.indexOf(g?.category ?: "").coerceAtLeast(0))};b.addView(category)
        b.addView(label(c,"2 · Thời hạn"));val due=dateField(c,b,g?.due ?: PgtDates.add(PgtDates.today(),30))
        val quick=LinearLayout(c);b.addView(quick)
        listOf(7,30,90,365).forEach{days->quick.addView(PgtVisual.action(c,"${days}n"){due.setText(PgtDates.add(PgtDates.today(),days))},LinearLayout.LayoutParams(0,-2,1f))}
        b.addView(label(c,"3 · Cách đo tiến độ"));val mode=Spinner(c).apply{adapter=ArrayAdapter(c,android.R.layout.simple_spinner_dropdown_item,listOf("Theo công việc hoàn thành","Theo số lượng tích lũy"));setSelection(if((g?.target ?: 0.0)>0)1 else 0)};b.addView(mode)
        val target=field(c,b,"Số lượng mục tiêu (VD: 300)",g?.target?.takeIf{it>0}?.let{PgtMeasure.number(it)} ?: "").apply{inputType=android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL}
        val unit=field(c,b,"Đơn vị (trang, km, buổi, phút…)",g?.unit ?: "")
        val presets=LinearLayout(c);b.addView(presets)
        listOf(Triple("Đọc sách","trang","300"),Triple("Chạy bộ","km","50")).forEach{(cat,u,v)->presets.addView(PgtVisual.action(c,cat){category.setSelection(categories.indexOf(cat));mode.setSelection(1);unit.setText(u);target.setText(v)},LinearLayout.LayoutParams(0,-2,1f))}
        mode.onItemSelectedListener=object:AdapterView.OnItemSelectedListener{override fun onNothingSelected(parent:AdapterView<*>?){};override fun onItemSelected(parent:AdapterView<*>?,view:View?,position:Int,id:Long){target.visibility=if(position==1)View.VISIBLE else View.GONE;unit.visibility=target.visibility}}
        dialog(c,if(g==null)"Tạo mục tiêu mới" else "Chỉnh sửa mục tiêu",b){
            val n=name.text.toString().trim();val d=due.text.toString();val quantitative=mode.selectedItemPosition==1;val amount=if(quantitative)target.text.toString().replace(',','.').toDoubleOrNull() else 0.0;val u=if(quantitative)unit.text.toString().trim() else ""
            when {n.length !in 1..120->"Tên mục tiêu từ 1 đến 120 ký tự";!PgtDates.valid(d)||d<(g?.created ?: PgtDates.today())->"Hạn không thể trước ngày tạo";g!=null&&store.tasks(g.id).any{it.due>d}->"Hạn mục tiêu phải sau hạn mọi công việc";amount==null||!amount.isFinite()||amount>1e9||quantitative&&(amount<=0||u.isBlank())->"Nhập số lượng và đơn vị hợp lệ";g!=null&&store.metrics(g.id).isNotEmpty()&&(u!=g.unit||!quantitative)->"Đã có nhật ký đo lường; hãy giữ đơn vị và cách đo";else->{store.saveGoalDetails(g?.id,n,d,categories[category.selectedItemPosition],desc.text.toString().trim().take(1000),u,amount);changed();null}}
        }
    }
    fun metric(c:Context,store:PgtStore,g:PgtGoal,m:PgtMetric?,changed:()->Unit){
        val b=box(c);b.addView(label(c,"Ghi nhận số lượng (${g.unit})"));val amount=field(c,b,"Số lượng",m?.let{PgtMeasure.number(it.amount)} ?: "").apply{inputType=android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL};val date=dateField(c,b,m?.date ?: PgtDates.today());val note=field(c,b,"Ghi chú (tùy chọn)",m?.note ?: "")
        dialog(c,if(m==null)"Cập nhật tiến độ" else "Sửa lần ghi nhận",b){val a=amount.text.toString().replace(',','.').toDoubleOrNull();val d=date.text.toString();if(a==null||!a.isFinite()||a<=0||a>1e9||!PgtDates.valid(d)||d<g.created||d>PgtDates.today())"Số lượng hoặc ngày không hợp lệ" else {store.saveMetric(m?.id,g.id,d,a,note.text.toString().take(500));changed();null}}
    }
    fun task(c:Context,store:PgtStore,g:PgtGoal,t:PgtTask?,changed:()->Unit) { val b=box(c); val name=field(c,b,"Tên công việc",t?.name ?: ""); b.addView(label(c,"Hạn công việc")); val due=dateField(c,b,t?.due ?: g.due); b.addView(label(c,"Mức quan trọng")); val imp=Spinner(c).apply { adapter=ArrayAdapter(c,android.R.layout.simple_spinner_dropdown_item,listOf("1 · Thấp","2 · Vừa","3 · Cao")); setSelection((t?.importance ?: 2)-1) }; b.addView(imp); dialog(c,if(t==null)"Thêm công việc" else "Sửa công việc",b){ val n=name.text.toString().trim(); val d=due.text.toString(); if(n.isBlank()) "Nhập tên công việc" else if(!PgtDates.valid(d)||d>g.due||d<g.created) "Hạn phải nằm trong thời gian mục tiêu" else { store.saveTask(t?.id,g.id,n,d,imp.selectedItemPosition+1); changed(); null } } }
    fun event(c:Context,store:PgtStore,date:String,e:PgtEvent?,changed:()->Unit) { val b=box(c); val name=field(c,b,"Tên hoạt động",e?.name ?: ""); b.addView(label(c,"Ngày bắt đầu")); val day=dateField(c,b,e?.date ?: date); b.addView(label(c,"Giờ bắt đầu")); val start=timeField(c,b,"Bắt đầu",e?.start ?: 540); b.addView(label(c,"Giờ kết thúc")); val end=timeField(c,b,"Kết thúc",e?.end ?: 600); b.addView(Button(c).apply{text="Kết thúc lúc 24:00";setOnClickListener{end.setText("24:00")}}); val repeat=CheckBox(c).apply { text="Lặp mỗi tuần (đến khi sửa hoặc xóa)"; isChecked=e?.weekly ?: false }; b.addView(repeat); b.addView(label(c,"Liên kết công việc (không bắt buộc)")); val tasks=store.tasks().filter { !it.done || it.id==e?.taskId }; val choice=Spinner(c).apply { adapter=ArrayAdapter(c,android.R.layout.simple_spinner_dropdown_item,listOf("Không liên kết")+tasks.map{"${store.goal(it.goalId)?.name ?: "Mục tiêu"} · ${it.name}"}); setSelection((tasks.indexOfFirst{it.id==e?.taskId}+1).coerceAtLeast(0)) }; b.addView(choice); b.addView(label(c,"Liên kết mục tiêu (nếu không chọn công việc)"));val goals=store.goals();val goalChoice=Spinner(c).apply{adapter=ArrayAdapter(c,android.R.layout.simple_spinner_dropdown_item,listOf("Không liên kết")+goals.map{it.name});setSelection(goals.indexOfFirst{it.id==e?.goalId}+1)};b.addView(goalChoice); val scroll=ScrollView(c).apply { addView(b) }; val d=AlertDialog.Builder(c).setTitle(if(e==null || e.id==0L)"Thêm hoạt động" else "Sửa hoạt động").setView(scroll).setNegativeButton("Hủy",null).setPositiveButton("Lưu",null).create(); d.setOnShowListener { d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener { val n=name.text.toString().trim(); val s=PgtDates.minutes(start.text.toString()); val f=PgtDates.minutes(end.text.toString()); val dt=day.text.toString(); val error=when { n.isBlank()->"Nhập tên hoạt động"; !PgtDates.valid(dt)||s==null||f==null||s>=f->"Ngày hoặc giờ không hợp lệ"; else -> if(store.saveEvent(PgtEvent(e?.id ?: 0,n,dt,s,f,repeat.isChecked,tasks.getOrNull(choice.selectedItemPosition-1)?.id,e?.ai ?: false,tasks.getOrNull(choice.selectedItemPosition-1)?.goalId ?: goals.getOrNull(goalChoice.selectedItemPosition-1)?.id))==null) "Trùng giờ với hoạt động khác" else null }; if(error==null){d.dismiss();changed()} else Toast.makeText(c,error,Toast.LENGTH_LONG).show() } }; d.show() }
    fun confirm(c:Context,message:String,action:()->Unit) { AlertDialog.Builder(c).setTitle("Xác nhận").setMessage(message).setNegativeButton("Hủy",null).setPositiveButton("Xóa"){_,_->action()}.show() }
    fun eventMenu(c:Context,store:PgtStore,date:String,e:PgtEvent,changed:()->Unit) { AlertDialog.Builder(c).setTitle(e.name).setItems(arrayOf("Sửa hoạt động","Xóa hoạt động")){_,i->if(i==0) event(c,store,date,e,changed) else confirm(c,if(e.weekly)"Xóa toàn bộ chuỗi lặp?" else "Xóa hoạt động này?"){store.deleteEvent(e.id);changed()} }.show() }
}
