package com.example.personalgoaltracker
import android.content.Intent
import android.widget.*
import androidx.appcompat.app.AlertDialog

object RoadmapUi {
 fun open(c:android.app.Activity,store:PgtStore,goalId:Long=0){
  val goals=store.goals().filter{!store.completed(it)&&it.due>=PgtDates.today()};if(goals.isEmpty()){Toast.makeText(c,"Hãy tạo mục tiêu đang thực hiện và chưa quá hạn trước",Toast.LENGTH_LONG).show();return}
  val box=LinearLayout(c).apply{orientation=LinearLayout.VERTICAL;setPadding(PgtVisual.dp(c,18),8,PgtVisual.dp(c,18),8)}
  fun spinner(title:String,items:List<String>):Spinner {box.addView(PgtVisual.label(c,title,14f,bold=true));return Spinner(c).apply{adapter=ArrayAdapter(c,android.R.layout.simple_spinner_dropdown_item,items);box.addView(this)}}
  val goal=spinner("Mục tiêu",goals.map{it.name});goal.setSelection(goals.indexOfFirst{it.id==goalId}.coerceAtLeast(0))
  val days=spinner("Khoảng thời gian",listOf("7 ngày","14 ngày","30 ngày"));val duration=spinner("Thời lượng mỗi buổi",listOf("30 phút","60 phút","90 phút","120 phút"));duration.setSelection(1)
  val period=spinner("Khung giờ ưu tiên",listOf("Tự chọn thời gian rảnh","Sáng (06:00–12:00)","Chiều (12:00–18:00)","Tối (18:00–22:00)"))
  val weekends=CheckBox(c).apply{text="Cho phép cuối tuần";isChecked=true};box.addView(weekends)
  AlertDialog.Builder(c).setTitle("✦ Tạo lộ trình bằng AI").setView(ScrollView(c).apply{addView(box)}).setNegativeButton("Hủy",null).setPositiveButton("Tiếp tục"){_,_->
   val g=goals[goal.selectedItemPosition];val count=listOf(7,14,30)[days.selectedItemPosition];val minutes=listOf(30,60,90,120)[duration.selectedItemPosition];val end=minOf(g.due,PgtDates.add(PgtDates.today(),count-1));val prompt="Lập thời khóa biểu cho mục tiêu ID ${g.id} (${g.name}) từ ${PgtDates.today()} đến $end. Mỗi buổi $minutes phút, tối đa một buổi mỗi ngày. Ưu tiên ${period.selectedItem}. ${if(weekends.isChecked)"Có thể học cuối tuần" else "Không xếp lịch cuối tuần"}. Chỉ chọn khung giờ rảnh; ưu tiên liên kết công việc hiện có. Trả actions loại event với ngày giờ cụ thể; nếu không đủ thời gian hãy giải thích."
   c.startActivity(Intent(c,AiAssistantActivity::class.java).putExtra("roadmapPrompt",prompt).putExtra("roadmapGoal",g.id).putExtra("roadmapEnd",end).putExtra("roadmapMinutes",minutes).putExtra("roadmapWeekends",weekends.isChecked).putExtra("roadmapPeriod",period.selectedItemPosition))
  }.show()
 }
}
