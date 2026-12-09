package com.example.personalgoaltracker

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import java.util.Calendar

class PgtReminder : BroadcastReceiver() {
    companion object {
        const val PREF="pgt_settings"
        const val TASKS="tasks"
        const val RISK="risk"
        fun clearSent(c:Context) {
            val pref=PgtSession.settings(c)
            pref.edit().apply { pref.all.keys.filter{it.startsWith("sent:")}.forEach{remove(it)} }.apply()
        }
        fun stop(c:Context) {
            val alarm=c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent=Intent(c,PgtReminder::class.java).setAction("com.example.personalgoaltracker.REMINDER")
            PendingIntent.getBroadcast(c,741,intent,PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)?.let{alarm.cancel(it);it.cancel()}
            (c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(743)
        }
        fun start(c:Context, force:Boolean=false) {
            if(PgtSession.id(c)<=0){stop(c);return}
            val alarm=c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent=Intent(c,PgtReminder::class.java).setAction("com.example.personalgoaltracker.REMINDER")
            val existing=PendingIntent.getBroadcast(c,741,intent,PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
            val pref=PgtSession.settings(c)
            if(!pref.getBoolean(TASKS,true)&&!pref.getBoolean(RISK,true)) { existing?.let{alarm.cancel(it);it.cancel()};return }
            if(existing!=null&&!force)return
            val pi=PendingIntent.getBroadcast(c,741,intent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            alarm.setInexactRepeating(AlarmManager.ELAPSED_REALTIME_WAKEUP,SystemClock.elapsedRealtime()+60000,AlarmManager.INTERVAL_FIFTEEN_MINUTES,pi)
        }
    }
    override fun onReceive(c:Context,intent:Intent) {
        if(intent.action==Intent.ACTION_BOOT_COMPLETED){start(c,true);return}
        if(intent.action!="com.example.personalgoaltracker.REMINDER" || PgtSession.id(c)<=0)return
        if(Build.VERSION.SDK_INT>=33 && c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return
        val pref=PgtSession.settings(c);val tasks=pref.getBoolean(TASKS,true);val risk=pref.getBoolean(RISK,true);if(!tasks&&!risk)return
        val manager=c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if(Build.VERSION.SDK_INT>=26)manager.createNotificationChannel(NotificationChannel("pgt_reminders","Nhắc nhở mục tiêu",NotificationManager.IMPORTANCE_DEFAULT))
        val store=PgtStore.get(c);val today=PgtDates.today();val now=Calendar.getInstance();val minute=now.get(Calendar.HOUR_OF_DAY)*60+now.get(Calendar.MINUTE)
        val notices=mutableListOf<String>(); val keys=mutableListOf<String>()
        fun add(key:String,message:String){if(!pref.getBoolean(key,false)){keys.add(key);notices.add(message)}}
        if(tasks){store.events(today).filter{it.start in (minute-15)..(minute+30) && it.end>minute}.forEach{add("sent:$today:e:${it.id}","${PgtDates.time(it.start)} · ${it.name}")};store.tasks().filter{!it.done&&it.due<=today}.forEach{add("sent:$today:t:${it.id}","Đến hạn: ${it.name}")}}
        if(tasks)store.goals().filter{!store.completed(it)&&it.due<=today}.forEach{add("sent:$today:deadline:${it.id}","Mục tiêu đến hạn: ${it.name}")}
        if(risk)store.goals().filter{store.risk(it)>=60}.forEach{add("sent:$today:g:${it.id}","Nguy cơ cao: ${it.name}")}
        if(notices.isEmpty() || (Build.VERSION.SDK_INT>=24 && !manager.areNotificationsEnabled()))return
        val open=PendingIntent.getActivity(c,742,Intent(c,NoticeActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        @Suppress("DEPRECATION") val builder=if(Build.VERSION.SDK_INT>=26)Notification.Builder(c,"pgt_reminders") else Notification.Builder(c)
        val style=Notification.InboxStyle();notices.take(6).forEach{style.addLine(it)};if(notices.size>6)style.setSummaryText("+${notices.size-6} mục khác")
        manager.notify(743,builder.setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("${notices.size} lời nhắc · Personal Goal Tracker").setContentText(notices.first()).setStyle(style).setContentIntent(open).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).setCategory(Notification.CATEGORY_REMINDER).setColor(0xFF2058B5.toInt()).build())
        pref.edit().apply{keys.forEach{putBoolean(it,true)};pref.all.keys.filter{it.startsWith("sent:")&&!it.startsWith("sent:$today:")}.forEach{remove(it)}}.apply()
    }
}
