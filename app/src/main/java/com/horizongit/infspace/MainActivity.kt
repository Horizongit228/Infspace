package com.horizongit.infspace
import android.app.*
import android.os.*
import android.content.*
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.widget.*
import android.view.*
class MainActivity: Activity() {
 override fun onCreate(b: Bundle?) { super.onCreate(b)
 val p=getSharedPreferences("space",0)
 val accent=Color.rgb(157,169,255)
 val bg=Color.rgb(8,10,23)
 window.statusBarColor=bg;window.navigationBarColor=bg
 fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
 fun rounded(color:Int)=GradientDrawable().apply{setColor(color);cornerRadius=dp(18).toFloat()}
 val scroll=ScrollView(this).apply{setBackgroundColor(bg);clipToPadding=false}
 val l=LinearLayout(this).apply{orientation=1;setPadding(dp(22),dp(48),dp(22),dp(32))}
 scroll.addView(l);setContentView(scroll)
 fun label(s:String,size:Float,color:Int=Color.WHITE)=TextView(this).apply{text=s;textSize=size;setTextColor(color);setPadding(0,dp(8),0,dp(8))}
 l.addView(label("I N F I N I T Y   /   0 4",13f,accent))
 l.addView(label("Глубокий космос",34f).apply{typeface=Typeface.DEFAULT_BOLD})
 l.addView(label("Бесконечное путешествие по Вселенной",15f,0xffaab1cc.toInt()))
 fun card():LinearLayout=LinearLayout(this).apply{orientation=1;background=rounded(0xff171b32.toInt());setPadding(dp(16),dp(12),dp(16),dp(12));l.addView(this,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(12)})}
 val controls=card();controls.addView(label("Параметры полёта",20f))
 fun slider(title:String,key:String,initial:Int,max:Int){
 val value=label("$title  ·  ${p.getInt(key,initial)}%",14f);controls.addView(value)
 controls.addView(SeekBar(this).apply{this.max=max;progress=p.getInt(key,initial);progressTintList=ColorStateList.valueOf(accent);thumbTintList=ColorStateList.valueOf(accent);setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
 override fun onProgressChanged(s:SeekBar?,v:Int,u:Boolean){p.edit().putInt(key,v).apply();value.text="$title  ·  $v%"}
 override fun onStartTrackingTouch(s:SeekBar?){};override fun onStopTrackingTouch(s:SeekBar?){} })})
 }
 slider("Скорость","speed",50,100);slider("Яркость","brightness",70,100);slider("Плотность звёзд","density",70,100);slider("Палитра","color",20,100)
 val performance=card();performance.addView(label("Плавность",20f))
 val group=RadioGroup(this).apply{orientation=RadioGroup.HORIZONTAL}
 for(fps in listOf(30,60,120)){group.addView(RadioButton(this).apply{id=View.generateViewId();text="$fps FPS";setTextColor(Color.WHITE);buttonTintList=ColorStateList.valueOf(accent);isChecked=p.getInt("fps",120)==fps;setOnClickListener{p.edit().putInt("fps",fps).apply()}})}
 performance.addView(group)
 performance.addView(Switch(this).apply {
    text="Рендеринг в 4K"
    setTextColor(Color.WHITE)
    isChecked=p.getBoolean("ultra",true)
    setOnCheckedChangeListener { _,v -> p.edit().putBoolean("ultra",v).apply() }
 })
 performance.addView(label("Кадр 2160 × 3840 подгоняется под экран. Для большей плавности отключи 4K. При экономии энергии используется разрешение экрана.",13f,0xffaab1cc.toInt()))
 performance.addView(Switch(this).apply{text="Реакция на наклон";setTextColor(Color.WHITE);isChecked=p.getBoolean("gyro",true);setOnCheckedChangeListener{_,v->p.edit().putBoolean("gyro",v).apply()}})
 performance.addView(label("Двойное касание — гиперпрыжок. В режиме экономии частота снижается до 30 FPS.",13f,0xffaab1cc.toInt()))
 l.addView(Button(this).apply{text="НАЧАТЬ ПУТЕШЕСТВИЕ";setTextColor(bg);background=rounded(accent);setOnClickListener{startActivity(Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,ComponentName(this@MainActivity,SpaceService::class.java))) }},LinearLayout.LayoutParams(-1,dp(58)).apply{topMargin=dp(20)})
 }
}