package com.example.personalgoaltracker

import android.animation.ValueAnimator
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.animation.DecelerateInterpolator
import android.widget.*

/** Presentation helpers for dynamically built UI. Colours mirror res/values/colors.xml. */
object PgtVisual {
    val ink = Color.rgb(23,43,77)          // pgt_on_surface
    val muted = Color.rgb(85,102,126)      // pgt_on_surface_variant (WCAG AA on white)
    val blue = Color.rgb(32,88,181)        // pgt_primary
    private const val tonal = 0xFFE3ECFB.toInt()   // pgt_primary_container
    private const val link = 0xFF194A9C.toInt()    // pgt_link
    private const val track = 0xFFEDF1F7.toInt()   // pgt_divider
    fun dp(c: Context, n: Int) = PgtForms.dp(c,n)
    fun shape(color: Int, radius: Float, stroke: Int? = null, c: Context): GradientDrawable = GradientDrawable().apply {
        setColor(color); cornerRadius = radius*c.resources.displayMetrics.density
        stroke?.let { setStroke(dp(c,1),it) }
    }
    fun label(c: Context, title: String, size: Float = 14f, color: Int = ink, bold: Boolean = false) = TextView(c).apply {
        text=title; textSize=size; setTextColor(color)
        if(bold) typeface=Typeface.create("sans-serif-medium",Typeface.BOLD)
        setLineSpacing(dp(c,2).toFloat(),1f)
    }
    fun card(c: Context) = LinearLayout(c).apply {
        orientation=LinearLayout.VERTICAL; setBackgroundResource(R.drawable.pgt_ui_card)
        setPadding(dp(c,18),dp(c,16),dp(c,18),dp(c,16))
        layoutParams=LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(c,12)}
        // Touch feedback for cards that get a click listener; harmless for static cards.
        val out=TypedValue(); c.theme.resolveAttribute(android.R.attr.selectableItemBackground,out,true)
        if(out.resourceId!=0) foreground=c.getDrawable(out.resourceId)
        clipToOutline=true
    }
    fun bar(c: Context, progress: Int, color: Int = blue): FrameLayout = FrameLayout(c).apply {
        val h=dp(c,8)
        layoutParams=LinearLayout.LayoutParams(-1,h).apply { topMargin=dp(c,10);bottomMargin=dp(c,6) }
        background=shape(track,8f,c=c)
        val fill=android.view.View(c).apply{background=shape(color,8f,c=c)}
        addView(fill,FrameLayout.LayoutParams(0,-1))
        val p=progress.coerceIn(0,100)
        var animator:ValueAnimator?=null
        addOnLayoutChangeListener{_,left,_,right,_,oldLeft,_,oldRight,_->
            val target=(right-left)*p/100
            if(animator==null && right-left>0) {
                // First layout: grow the fill from 0 to its value.
                animator=ValueAnimator.ofInt(0,target).apply {
                    duration=650; interpolator=DecelerateInterpolator(1.6f)
                    addUpdateListener{ fill.layoutParams=FrameLayout.LayoutParams(it.animatedValue as Int,-1) }
                    start()
                }
            } else if(animator?.isRunning==false && right-left != oldRight-oldLeft && fill.layoutParams.width != target) {
                fill.layoutParams=FrameLayout.LayoutParams(target,-1)
            }
        }
    }
    fun action(c: Context, title: String, click: () -> Unit) = Button(c).apply {
        text=title; isAllCaps=false; textSize=13f; setTextColor(link); backgroundTintList=null
        typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL)
        background=RippleDrawable(ColorStateList.valueOf(0x1F2058B5),shape(tonal,12f,c=c),null)
        stateListAnimator=null; elevation=0f
        minHeight=dp(c,44); minimumHeight=dp(c,44);minWidth=0;minimumWidth=0; setPadding(dp(c,12),dp(c,6),dp(c,12),dp(c,6));setOnClickListener{click()}
    }
}
