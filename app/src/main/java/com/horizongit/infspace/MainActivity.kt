package com.horizongit.infspace
import android.app.*
import android.os.*
import android.content.*
import android.widget.*
class MainActivity: Activity() {
 override fun onCreate(b: Bundle?) { super.onCreate(b)
 val p=getSharedPreferences("space",0)
 val l=LinearLayout(this).apply { orientation=1; setPadding(32,64,32,32) }
 setContentView(l)
 l.addView(TextView(this).apply { text="Infinity Space 120"; textSize=28f })
 fun slider(label:String,key:String,initial:Int,max:Int) {
 l.addView(TextView(this).apply { text=label })
 l.addView(SeekBar(this).apply { this.max=max; progress=p.getInt(key,initial); setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener {
 override fun onProgressChanged(s:SeekBar?,v:Int,u:Boolean){p.edit().putInt(key,v).apply()}
 override fun onStartTrackingTouch(s:SeekBar?){}; override fun onStopTrackingTouch(s:SeekBar?){} }) })
 }
 slider("Скорость","speed",50,100); slider("Яркость","brightness",70,100); slider("Плотность звёзд","density",70,100); slider("Цвет","color",20,100)
 for(fps in listOf(30,60,120)) l.addView(Button(this).apply { text="$fps FPS"; setOnClickListener { p.edit().putInt("fps",fps).apply() } })
 l.addView(Switch(this).apply { text="Гироскоп"; isChecked=p.getBoolean("gyro",true); setOnCheckedChangeListener { _,v -> p.edit().putBoolean("gyro",v).apply() } })
 l.addView(Button(this).apply { text="Установить обои"; setOnClickListener { startActivity(Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,ComponentName(this@MainActivity,SpaceService::class.java))) } })
 }
}