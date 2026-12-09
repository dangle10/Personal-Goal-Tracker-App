package com.example.personalgoaltracker

object PgtMeasure {
    val categories=listOf("Cá nhân","Học tập","Công việc","Đọc sách","Chạy bộ","Sức khỏe","Tài chính","Khác")
    fun number(n:Double)=java.text.DecimalFormat("0.##",java.text.DecimalFormatSymbols(java.util.Locale.US)).format(n)
    fun horizon(g:PgtGoal):String = when(val days=PgtDates.days(g.created,g.due)){in 0..30->"Ngắn hạn";in 31..90->"Trung hạn";else->"Dài hạn"}
    fun color(category:String):Int=when(category){"Đọc sách"->0xFF7C3AED.toInt();"Chạy bộ","Sức khỏe"->0xFF0F766E.toInt();"Học tập"->0xFF2058B5.toInt();"Công việc"->0xFFB45309.toInt();"Tài chính"->0xFF047857.toInt();else->0xFF475569.toInt()}
    fun icon(category:String)=when(category){"Đọc sách"->"▤";"Chạy bộ","Sức khỏe"->"♥";"Học tập"->"✎";"Công việc"->"▣";"Tài chính"->"₫";else->"◎"}
}
