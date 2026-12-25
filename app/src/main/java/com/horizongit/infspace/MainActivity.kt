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
 l.addView(label("I N F I N I T Y   /   0 5",13f,accent))
 l.addView(label("Два космоса",34f).apply{typeface=Typeface.DEFAULT_BOLD})
 l.addView(label("Выбери сцену и настрой её под себя",15f,0xffaab1cc.toInt()))
 fun card():LinearLayout=LinearLayout(this).apply{orientation=1;background=rounded(0xff171b32.toInt());setPadding(dp(16),dp(12),dp(16),dp(12));l.addView(this,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(12)})}
 val mode=p.getInt("mode",0)
 val flight=mode==0
 val prefix="scene$mode."
 val tabs=LinearLayout(this)
 l.addView(tabs)
 listOf("01  /  Поток","02  /  Галактика").forEachIndexed { i,name ->
    tabs.addView(Button(this).apply {
        text=name
        isAllCaps=false
        setTextColor(if(mode==i)bg else accent)
        background=rounded(if(mode==i)accent else 0xff171b32.toInt())
        setOnClickListener { if(mode!=i){p.edit().putInt("mode",i).apply();recreate()} }
    },LinearLayout.LayoutParams(0,dp(50),1f).apply{setMargins(dp(2),dp(10),dp(2),0)})
 }
 l.addView(Button(this).apply {
    text="Посмотреть и установить"
    isAllCaps=false
    setOnClickListener {
        try {
            startActivity(Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(
                WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,ComponentName(this@MainActivity,SpaceService::class.java)))
        } catch(e: ActivityNotFoundException){
            runCatching { startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER)) }
              .onFailure { Toast.makeText(this@MainActivity,"Откройте живые обои в настройках телефона",Toast.LENGTH_LONG).show() }
        }
    }
 })
 var controls=card()
 controls.addView(label(if(flight)"Световые следы" else "Спираль и ядро",20f))
 fun slider(title:String,field:String,initial:Int=50,max:Int=100){
 val key=prefix+field
 val value=label("$title  ·  ${p.getInt(key,initial)}%",14f);controls.addView(value)
 controls.addView(SeekBar(this).apply{this.max=max;progress=p.getInt(key,initial);progressTintList=ColorStateList.valueOf(accent);thumbTintList=ColorStateList.valueOf(accent);setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
 override fun onProgressChanged(s:SeekBar?,v:Int,u:Boolean){p.edit().putInt(key,v).apply();value.text="$title  ·  $v%"}
 override fun onStartTrackingTouch(s:SeekBar?){};override fun onStopTrackingTouch(s:SeekBar?){} })})
 }
 slider(if(flight)"Скорость полёта" else "Скорость вращения","speed")
 slider(if(flight)"Длина следов" else "Сжатие диска","shape")
 slider(if(flight)"Толщина лучей" else "Размер галактики","scale")
 slider(if(flight)"Масштаб потока" else "Закрутка рукавов","detail")
 slider(if(flight)"Вращение · 50% без поворота" else "Наклон диска","angle")
 controls=card()
 controls.addView(label("Свет и цвет",20f))
 slider("Яркость","bright",70)
 slider("Плотность звёзд","density",70)
 slider(if(flight)"Ореол лучей" else "Сияние ядра","glow")
 slider(if(flight)"От красного к синему" else "Палитра пыли","colorShift")
 controls=card()
 controls.addView(label("Камера",20f))
 slider("Центр по горизонтали","offsetX")
 slider("Центр по вертикали","offsetY")
 slider("Дрейф камеры","motion")
 controls.addView(Switch(this).apply{
    text="Реакция на наклон"
    isChecked=p.getBoolean(prefix+"gyro",true)
    setOnCheckedChangeListener{_,v->p.edit().putBoolean(prefix+"gyro",v).apply()}
 })
 controls.addView(Button(this).apply {
    text="Сбросить эту сцену"
    setOnClickListener{
        val edit=p.edit()
        p.all.keys.filter{it.startsWith(prefix)}.forEach{edit.remove(it)}
        edit.apply()
        recreate()
    }
 })
 val performance=card();performance.addView(label("Общие настройки",20f))
 val group=RadioGroup(this).apply{orientation=RadioGroup.VERTICAL}
 for(fps in listOf(30,60,120)){group.addView(RadioButton(this).apply{id=View.generateViewId();text="$fps FPS";setTextColor(Color.WHITE);buttonTintList=ColorStateList.valueOf(accent);isChecked=p.getInt("fps",120)==fps;setOnClickListener{p.edit().putInt("fps",fps).apply()}})}
 performance.addView(group)
 performance.addView(Switch(this).apply {
    text="Рендеринг в 4K"
    setTextColor(Color.WHITE)
    isChecked=p.getBoolean("ultra",true)
    setOnCheckedChangeListener { _,v -> p.edit().putBoolean("ultra",v).apply() }
 })
 performance.addView(label("Кадр 2160 × 3840 подгоняется под экран. Для большей плавности отключи 4K. При экономии энергии используется разрешение экрана.",13f,0xffaab1cc.toInt()))
 performance.addView(label("Двойное касание — гиперпрыжок. В режиме экономии частота снижается до 30 FPS.",13f,0xffaab1cc.toInt()))
 }
}