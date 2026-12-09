package com.example.personalgoaltracker

import android.os.Bundle
import android.content.Intent
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.appcompat.app.AlertDialog
import kotlinx.coroutines.*

class AiAssistantActivity : PgtUiActivity() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var store: PgtStore
    private var accountId = 0L
    private lateinit var input: EditText
    private lateinit var share: CheckBox
    private lateinit var send: Button
    private lateinit var status: TextView
    private lateinit var chat: LinearLayout
    private lateinit var scroll: ScrollView
    private val history = mutableListOf<Pair<String,String>>()
    private var active: Job? = null
    private var applying = false
    private var lastQuestion=""
    private var proposalCard: LinearLayout? = null
    private fun roadmapError(a:AiAction):String? {
        val goal=intent.getLongExtra("roadmapGoal",0L);if(goal<=0)return null
        if(a !is AiAction.Event)return "Lộ trình chỉ gồm hoạt động lịch"
        val end=intent.getStringExtra("roadmapEnd") ?: return "Thiếu thời hạn lộ trình"
        val day=PgtDates.cal(a.date).get(java.util.Calendar.DAY_OF_WEEK)
        if(a.date>end)return "Ngoài khoảng lộ trình"
        if(!intent.getBooleanExtra("roadmapWeekends",true)&&(day==java.util.Calendar.SATURDAY||day==java.util.Calendar.SUNDAY))return "Không xếp lịch cuối tuần"
        if(a.end-a.start!=intent.getIntExtra("roadmapMinutes",60))return "Sai thời lượng đã chọn"
        return null
    }
    private fun validate(a:AiAction)=roadmapError(a) ?: AiPlanner.validate(store,a)
    private fun sameAccount() = !isFinishing && !isDestroyed && PgtSession.id(this)==accountId

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!PgtSession.ensure(this)) return
        accountId = PgtSession.id(this)
        store = PgtStore.get(this)
        setupUi(R.layout.activity_ai_assistant)
        input = findViewById(R.id.pgtUiMessage)
        share = findViewById(R.id.pgtAiShare)
        send = findViewById(R.id.pgtUiSend)
        status = findViewById(R.id.pgtAiStatus)
        chat = findViewById(R.id.pgtAiChat)
        scroll = findViewById(R.id.pgtAiScroll)
        share.setOnCheckedChangeListener { _,_ -> history.clear() }
        findViewById<View>(R.id.pgtUiPromptStudy).setOnClickListener { input.setText("Lập kế hoạch học tập cho mục tiêu hiện có, chia thành các công việc nhỏ.") }
        findViewById<View>(R.id.pgtUiPromptFree).setOnClickListener { input.setText("Phân tích thời gian rảnh trong 7 ngày tới và đề xuất lịch thực hiện công việc.") }
        findViewById<View>(R.id.pgtUiPromptGoal).setOnClickListener { input.setText("Đánh giá tiến độ, nguy cơ trễ hạn và công việc cần ưu tiên.") }
        findViewById<View>(R.id.pgtAiWeekly).setOnClickListener { input.setText("Tổng kết trạng thái mục tiêu hiện tại, đề xuất điều chỉnh cho tuần tới. Nêu rõ dữ liệu còn thiếu.") }
        send.setOnClickListener { if(active?.isActive == true) active?.cancel() else request() }
        findViewById<View>(R.id.pgtAiClear).setOnClickListener {
            active?.cancel(); history.clear(); chat.removeAllViews(); proposalCard=null;lastQuestion=""
            findViewById<View>(R.id.pgtAiRetry).visibility=View.GONE;findViewById<View>(R.id.pgtAiSuggestions).visibility=View.VISIBLE
            status.text="Đã xóa cuộc trò chuyện trên màn hình."
        }
        status.text = "Sẵn sàng · ${getString(R.string.pgt_ai_model)}"
        intent.getStringExtra("roadmapPrompt")?.let{input.setText(it);share.isChecked=true;status.text="Xem lại yêu cầu và bấm Gửi để tạo lộ trình."}
        val suggestions=findViewById<View>(R.id.pgtAiSuggestions)
        findViewById<View>(R.id.pgtAiSuggestionsToggle).setOnClickListener{suggestions.visibility=if(suggestions.visibility==View.VISIBLE)View.GONE else View.VISIBLE}
        findViewById<View>(R.id.pgtAiRetry).setOnClickListener{if(active?.isActive!=true&&lastQuestion.isNotBlank()){input.setText(lastQuestion);request()}}
    }
    private fun message(title: String, body: String) {
        val user=title=="Bạn";val c=this
        val bubble=PgtVisual.card(this).apply{
            background=PgtVisual.shape(if(user)PgtVisual.blue else 0xFFFFFFFF.toInt(),18f,c=c)
            layoutParams=LinearLayout.LayoutParams((resources.displayMetrics.widthPixels*0.80).toInt(),-2).apply{gravity=if(user)Gravity.END else Gravity.START;bottomMargin=PgtVisual.dp(c,12)}
            addView(PgtVisual.label(c,title,12f,if(user)0xFFDCE9FF.toInt() else PgtVisual.blue,true));addView(PgtVisual.label(c,body,15f,if(user)0xFFFFFFFF.toInt() else PgtVisual.ink).apply{setTextIsSelectable(true);setLineSpacing(PgtVisual.dp(c,3).toFloat(),1f)})
            if(!user)addView(PgtVisual.action(c,"Sao chép"){(getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("Gemini",body))})
        };chat.addView(bubble)
        scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
    }
    private fun request() {
        if (!sameAccount() || applying) return
        val q = input.text.toString().trim()
        if (q.length !in 1..1600) { input.error="Nhập từ 1 đến 1600 ký tự"; return }
        val include = share.isChecked
        val disclosure = if(include) "Câu hỏi, tối đa 3 lượt hội thoại, tên mục tiêu/công việc, hạn, tiến độ, điểm rủi ro, số nhật ký và khung giờ bận/rảnh trong 30 ngày sẽ được gửi tới Google Gemini. Không gửi nội dung nhật ký, email, mật khẩu hoặc token. Không nhập thông tin nhạy cảm. Dịch vụ có chính sách xử lý dữ liệu riêng."
            else "Câu hỏi và tối đa 3 lượt hội thoại trong chế độ tư vấn chung sẽ được gửi tới Google Gemini. Không gửi dữ liệu mục tiêu/lịch từ SQLite. Không nhập thông tin nhạy cảm."
        AlertDialog.Builder(this).setTitle("Gửi dữ liệu tới AI?").setMessage(disclosure)
            .setNegativeButton("Hủy",null).setPositiveButton("Đồng ý và gửi") { _,_ -> runRequest(q,include) }.show()
    }
    private fun runRequest(q:String, include:Boolean) {
        if (!sameAccount() || active?.isActive == true || applying) return
        proposalCard?.let { chat.removeView(it) }; proposalCard=null
        val past = history.toList()
        findViewById<View>(R.id.pgtAiSuggestions).visibility=View.GONE;findViewById<View>(R.id.pgtAiRetry).visibility=View.GONE
        lastQuestion=q; input.text.clear(); message("Bạn",q)
        send.text="Dừng"; share.isEnabled=false; status.text="Gemini đang phân tích…"
        active = scope.launch {
            try {
                val snapshot = if(include) withContext(Dispatchers.IO) { AiContextBuilder.build(store,intent.getLongExtra("roadmapGoal",0L)) } else null
                val reply = GeminiService(applicationContext).ask(q,snapshot,past){model->if(sameAccount())status.text="Đang xử lý · $model"}
                if (!sameAccount()) return@launch
                history.add(q to reply.text); while(history.size>3) history.removeAt(0)
                message("Gemini · ${reply.model}",reply.text)
                status.text = if(reply.discarded>0) "Đã loại ${reply.discarded} đề xuất sai định dạng." else "Đã nhận phản hồi · ${reply.model}"
                val goal=intent.getLongExtra("roadmapGoal",0L)
                val proposed=if(goal>0)reply.actions.filterIsInstance<AiAction.Event>().map{it.copy(goalId=goal)} else reply.actions
                if(proposed.isNotEmpty())showActions(proposed)
            } catch(e: TimeoutCancellationException) {
                if(sameAccount()){status.text="AI phản hồi quá lâu. Hãy thử lại với câu hỏi ngắn hơn.";findViewById<View>(R.id.pgtAiRetry).visibility=View.VISIBLE}
            } catch(e: CancellationException) {
                if(sameAccount()) status.text="Đã dừng chờ phản hồi."; throw e
            } catch(e: Exception) {
                if(sameAccount()) {
                    val detail = when {
                        e is IllegalStateException && e.message.orEmpty().startsWith("Các model") -> e.message.orEmpty()
                        e is org.json.JSONException -> "AI trả về định dạng không hợp lệ. Hãy thử lại."
                        e is IllegalStateException && e.message.orEmpty().startsWith("Chưa cấu hình Firebase") -> e.message.orEmpty()
                        else -> "Không xử lý được yêu cầu AI. Kiểm tra Internet, Firebase AI Logic, App Check, model và hạn mức."
                    }
                    status.text=detail
                    findViewById<View>(R.id.pgtAiRetry).visibility=View.VISIBLE
                    android.util.Log.w("PgtAI", "AI request failed: ${e.javaClass.simpleName}")
                }
            } finally { if(sameAccount()) { send.text="Gửi";share.isEnabled=true } }
        }
    }
    private fun description(a:AiAction):String = when(a) {
        is AiAction.Task -> "Công việc: ${a.name}\nMục tiêu: ${store.goal(a.goalId)?.name ?: "Không tồn tại"}\nHạn: ${PgtDates.display(a.due)} · Quan trọng: ${a.importance}/3"
        is AiAction.Event -> "Lịch: ${a.name}\n${PgtDates.display(a.date)} · ${PgtDates.time(a.start)}–${PgtDates.time(a.end)}" + (a.taskId?.let { id -> "\nCông việc: ${store.tasks().firstOrNull{it.id==id}?.name ?: "Không tồn tại"}" } ?: (a.goalId?.let{ "\nMục tiêu: ${store.goal(it)?.name ?: "Không tồn tại"}" } ?: "\nKhông liên kết công việc"))
    }
    private fun showActions(initial:List<AiAction>) {
        proposalCard?.let { chat.removeView(it) }
        val items = initial.sortedWith(compareBy<AiAction>{if(it is AiAction.Event)it.date else ""}.thenBy{if(it is AiAction.Event)it.start else 0}).toMutableList()
        val chosen = BooleanArray(items.size) { false }
        val card = PgtVisual.card(this)
        proposalCard=card; chat.addView(card)
        fun render() {
            card.removeAllViews()
            card.addView(PgtVisual.label(this,"Đề xuất · Chưa lưu",18f,PgtVisual.ink,true))
            card.addView(PgtVisual.label(this,"Chọn mục muốn lưu. Có thể sửa từng mục; kiểm tra lại khi xác nhận.",13f,PgtVisual.muted))
            card.addView(PgtVisual.action(this,"Chọn tất cả mục hợp lệ"){items.forEachIndexed{i,a->chosen[i]=validate(a)==null};render()})
            card.addView(PgtVisual.action(this,"Xem bảng lịch dự kiến"){val events=items.filterIsInstance<AiAction.Event>().sortedWith(compareBy<AiAction.Event>{it.date}.thenBy{it.start});val table=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(24,12,24,12)};if(events.isEmpty())table.addView(PgtVisual.label(this,"Chưa có hoạt động lịch"));events.groupBy{it.date}.forEach{(date,es)->table.addView(PgtVisual.label(this,PgtDates.display(date),16f,PgtVisual.blue,true));es.forEach{e->table.addView(PgtVisual.label(this,"${PgtDates.time(e.start)}–${PgtDates.time(e.end)}   ${e.name}",14f));validate(e)?.let{table.addView(PgtVisual.label(this,it,12f,0xFFB91C1C.toInt()))}}};AlertDialog.Builder(this).setTitle("Bảng lộ trình · Chưa lưu").setView(ScrollView(this).apply{addView(table)}).setPositiveButton("Đóng",null).show()})
            items.forEachIndexed { i,a ->
                val invalid = validate(a)
                if(invalid!=null) chosen[i]=false
                val check = CheckBox(this).apply {
                    text=description(a)+(invalid?.let { "\nKhông hợp lệ: $it" } ?: "")
                    setTextColor(PgtVisual.ink); isChecked=chosen[i]; isEnabled=invalid==null
                    setOnCheckedChangeListener { _,v -> chosen[i]=v }
                }
                card.addView(check)
                card.addView(PgtVisual.action(this,"Chỉnh đề xuất ${i+1}") {
                    if(!applying && sameAccount()) edit(a) { updated -> items[i]=updated; chosen[i]=false; render() }
                })
            }
            card.addView(PgtVisual.action(this,"Lưu các đề xuất đã chọn") {
                if(applying || !sameAccount()) return@action
                val selected = items.filterIndexed { i,_ -> chosen[i] }
                if(selected.isEmpty()) { Toast.makeText(this,"Hãy chọn ít nhất một đề xuất.",Toast.LENGTH_SHORT).show(); return@action }
                AlertDialog.Builder(this).setTitle("Xác nhận lưu ${selected.size} đề xuất")
                    .setMessage(selected.joinToString("\n\n") { description(it) })
                    .setNegativeButton("Hủy",null).setPositiveButton("Lưu vào SQLite") { _,_ ->
                        if(sameAccount() && !applying) {
                            applying=true
                            // Short transaction on UI thread: no asynchronous cross-account writes.
                            try {
                                selected.forEach{validate(it)?.let{error(it)}}
                                if(intent.getLongExtra("roadmapGoal",0L)>0)require(selected.filterIsInstance<AiAction.Event>().groupBy{it.date}.values.none{it.size>1}){"Chỉ chọn một buổi mỗi ngày"}
                                val n=AiPlanner.save(store,selected)
                                chat.removeView(card); proposalCard=null
                                runCatching { PgtReminder.start(this) }.onFailure { status.text="Đã lưu nhưng chưa cập nhật được nhắc nhở." }
                                message("Hệ thống","Đã lưu $n đề xuất. Mở Mục tiêu hoặc Lịch để xem và chỉnh sửa.")
                                selected.filterIsInstance<AiAction.Event>().minByOrNull{it.date}?.let{first->chat.addView(PgtVisual.action(this,"Mở Calendar ›"){startActivity(Intent(this,WeekDataActivity::class.java).putExtra("date",first.date))})}
                            } catch(e:Exception) {
                                status.text="Không lưu được toàn bộ đề xuất: ${e.message ?: "Dữ liệu không hợp lệ"}. Không có thay đổi nếu transaction thất bại."
                                render()
                            } finally { applying=false }
                        }
                    }.show()
            })
            card.addView(PgtVisual.action(this,"Bỏ đề xuất") { if(!applying) { chat.removeView(card); proposalCard=null } })
        }
        render(); scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
    }
    private fun edit(a:AiAction, changed:(AiAction)->Unit) {
        val box=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL;setPadding(PgtForms.dp(this@AiAssistantActivity,18),8,PgtForms.dp(this@AiAssistantActivity,18),8) }
        fun field(label:String,value:String):EditText {
            box.addView(PgtVisual.label(this,label,13f,PgtVisual.muted))
            return EditText(this).apply { setSingleLine();setText(value); box.addView(this) }
        }
        val name=field("Tên",when(a){is AiAction.Task->a.name;is AiAction.Event->a.name})
        val date=field("Ngày (YYYY-MM-DD)",when(a){is AiAction.Task->a.due;is AiAction.Event->a.date})
        val first=when(a){is AiAction.Task->field("Mức quan trọng (1–3)",a.importance.toString());is AiAction.Event->field("Giờ bắt đầu (HH:mm)",PgtDates.time(a.start))}
        val end=if(a is AiAction.Event) field("Giờ kết thúc (HH:mm)",PgtDates.time(a.end)) else null
        val d=AlertDialog.Builder(this).setTitle("Chỉnh trước khi lưu").setView(ScrollView(this).apply{addView(box)})
            .setNegativeButton("Hủy",null).setPositiveButton("Áp dụng",null).create()
        d.setOnShowListener { d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            try {
                val n=name.text.toString().trim(); val dt=date.text.toString().trim(); require(PgtDates.valid(dt)){"Ngày không hợp lệ"}
                val updated=when(a){
                    is AiAction.Task -> a.copy(name=n,due=dt,importance=first.text.toString().toIntOrNull() ?: 0)
                    is AiAction.Event -> a.copy(name=n,date=dt,start=PgtDates.minutes(first.text.toString()) ?: -1,end=PgtDates.minutes(end!!.text.toString()) ?: -1)
                }
                validate(updated)?.let { error(it) }
                changed(updated); d.dismiss()
            } catch(e:Exception){Toast.makeText(this,e.message ?: "Dữ liệu không hợp lệ",Toast.LENGTH_LONG).show()}
        } }; d.show()
    }
    override fun onDestroy() { scope.cancel();super.onDestroy() }
}
