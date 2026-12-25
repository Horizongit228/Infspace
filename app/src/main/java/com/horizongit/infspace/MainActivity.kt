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
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import javax.microedition.khronos.opengles.GL10
import javax.microedition.khronos.egl.EGLConfig

class MainActivity: Activity() {
 private lateinit var preview:GLSurfaceView
 private val tick=object:Runnable {
    override fun run(){preview.requestRender();preview.postDelayed(this,40L)}
 }
 override fun onResume(){super.onResume();preview.onResume();preview.post(tick)}
 override fun onPause(){preview.removeCallbacks(tick);preview.onPause();super.onPause()}
 override fun onCreate(b: Bundle?) { super.onCreate(b)
 val p=getSharedPreferences("space",0)
 val accent=Color.rgb(157,169,255)
 val bg=Color.rgb(8,10,23)
 window.statusBarColor=bg;window.navigationBarColor=bg
 fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
 fun rounded(color:Int)=GradientDrawable().apply{setColor(color);cornerRadius=dp(18).toFloat()}
 val scroll=ScrollView(this).apply{setBackgroundColor(bg);clipToPadding=false}
 val l=LinearLayout(this).apply{orientation=1;setPadding(dp(22),dp(8),dp(22),dp(32))}
 scroll.addView(l)
 fun label(s:String,size:Float,color:Int=Color.WHITE)=TextView(this).apply{text=s;textSize=size;setTextColor(color);setPadding(0,dp(8),0,dp(8))}
 fun card():LinearLayout=LinearLayout(this).apply{orientation=1;background=rounded(0xff171b32.toInt());setPadding(dp(16),dp(12),dp(16),dp(12));l.addView(this,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(12)})}
 val mode=p.getInt("mode",0)
 val flight=mode==0
 val prefix="scene$mode."
 val jump=JumpClock()
 val root=LinearLayout(this).apply{orientation=1;setBackgroundColor(bg)}
 setContentView(root)
 root.setOnApplyWindowInsetsListener { v,i -> v.setPadding(i.systemWindowInsetLeft,i.systemWindowInsetTop,i.systemWindowInsetRight,i.systemWindowInsetBottom);i }
 preview=GLSurfaceView(this).apply{
    setEGLContextClientVersion(3)
    setRenderer(object:GLSurfaceView.Renderer{
        var program=0
        var last=0L
        var time=0f
        val names=listOf("bright","density","scale","angle","detail","offsetX","offsetY","motion","colorShift","glow","shape","accent","depth","aurora","parallax")
        val ids=HashMap<String,Int>()
        override fun onSurfaceCreated(gl:GL10?,config:EGLConfig?){
            program=GLES30.glCreateProgram()
            fun attach(kind:Int,source:String){
                val shader=GLES30.glCreateShader(kind)
                GLES30.glShaderSource(shader,source)
                GLES30.glCompileShader(shader)
                GLES30.glAttachShader(program,shader)
                GLES30.glDeleteShader(shader)
            }
            attach(GLES30.GL_VERTEX_SHADER,"#version 300 es\nvoid main(){gl_Position=vec4(vec2((gl_VertexID<<1)&2,gl_VertexID&2)*2.-1.,0.,1.);}")
            attach(GLES30.GL_FRAGMENT_SHADER,assets.open("space.frag").bufferedReader().use{it.readText()})
            GLES30.glLinkProgram(program)
            GLES30.glUseProgram(program)
            for(key in names+listOf("mode","t","res","warp","progress"))ids[key]=GLES30.glGetUniformLocation(program,key)
            GLES30.glUniform1f(ids.getValue("mode"),mode.toFloat())
        }
        override fun onSurfaceChanged(gl:GL10?,w:Int,h:Int){
            GLES30.glViewport(0,0,w,h)
            GLES30.glUniform2f(ids.getValue("res"),w.toFloat(),h.toFloat())
        }
        override fun onDrawFrame(gl:GL10?){
            val now=System.nanoTime()
            val dt=if(last==0L)0f else ((now-last)*1e-9f).coerceIn(0f,.1f)
            jump.step(dt,p.getInt(prefix+"duration",50),
                if(p.getBoolean(prefix+"auto",false))p.getInt(prefix+"interval",35).coerceAtLeast(10) else 0,
                p.getInt(prefix+"strength",85))
            time+=dt*(p.getInt(prefix+"speed",50)*.02f+jump.boost)
            GLES30.glUniform1f(ids.getValue("progress"),jump.progress)
            GLES30.glUniform1f(ids.getValue("warp"),jump.boost)
            last=now
            GLES30.glUniform1f(ids.getValue("t"),time)
            for(key in names){
                val base=when(key){"motion"->0;"bright","density"->70;"accent","depth","aurora"->55;"parallax"->70;else->50}
                GLES30.glUniform1f(ids.getValue(key),p.getInt(prefix+key,base)*.01f)
            }
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES,0,3)
        }
    })
    renderMode=GLSurfaceView.RENDERMODE_WHEN_DIRTY
 }
 preview.contentDescription="Запустить гиперпрыжок"
 preview.setOnClickListener{jump.trigger()}
 val ph=minOf(dp(210),resources.displayMetrics.heightPixels/4)
 root.addView(preview,LinearLayout.LayoutParams(-1,ph))
 root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
 l.addView(label("Коснись превью для гиперпрыжка",14f,accent))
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
    text="Открыть на весь экран и установить"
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
 val presets=LinearLayout(this)
 l.addView(presets)
 val styles=if(flight)listOf("Штиль","Неон","Разгон") else listOf("Сапфир","Янтарь","Сирень")
 val options=if(flight)listOf(
    listOf(18,40,20,28,24,85,72,22), listOf(48,75,58,42,85,80,35,66),listOf(94,90,88,64,96,42,64,89)
 )else listOf(
    listOf(26,78,54,35,64,50,98,65),listOf(40,66,38,59,72,14,3,70),listOf(21,92,65,48,65,15,55,45)
 )
 styles.forEachIndexed { i,name ->
    presets.addView(Button(this).apply{
        text=name
        isAllCaps=false
        textSize=13f
        setOnClickListener{
            val edit=p.edit()
            listOf("speed","density","shape","scale","glow","colorShift","accent","depth").forEachIndexed{j,key->
                edit.putInt(prefix+key,options[i][j])
            }
            edit.apply()
            recreate()
        }
    },LinearLayout.LayoutParams(0,-2,1f))
 }
 var controls=card()
 controls.addView(label(if(flight)"Световые следы" else "Спираль и ядро",20f))
 fun slider(title:String,field:String,initial:Int=50,max:Int=100){
 val key=prefix+field
 fun caption(v:Int)=title+"  ·  "+when(field){
    "duration"->"%.1f с".format(1.8f+.036f*v)
    "interval"->"${v.coerceAtLeast(10)} с"
    else->"$v%"
 }
 val value=label(caption(p.getInt(key,initial)),14f);controls.addView(value)
 controls.addView(SeekBar(this).apply{this.max=max;if(field=="interval")min=10;progress=p.getInt(key,initial);progressTintList=ColorStateList.valueOf(accent);thumbTintList=ColorStateList.valueOf(accent);setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
 override fun onProgressChanged(s:SeekBar?,v:Int,u:Boolean){p.edit().putInt(key,v).apply();value.text=caption(v)}
 override fun onStartTrackingTouch(s:SeekBar?){};override fun onStopTrackingTouch(s:SeekBar?){} })})
 }
 slider(if(flight)"Скорость полёта" else "Скорость вращения","speed")
 slider(if(flight)"Длина следов" else "Сжатие диска","shape")
 slider(if(flight)"Толщина лучей" else "Размер галактики","scale")
 slider(if(flight)"Масштаб потока" else "Закрутка рукавов","detail")
 slider(if(flight)"Вращение · 50% без поворота" else "Наклон диска","angle")
 controls=card()
 controls.addView(label("Свет и цвет",20f))
 slider(if(flight)"Оттенок лучей" else "Температура туманности","accent",55)
 slider(if(flight)"Звёзды вдали" else "Контраст пылевых полос","depth",55)
 slider(if(flight)"Свет в центре" else "Сияние туманности","aurora",55)
 slider("Яркость","bright",70)
 slider("Плотность звёзд","density",70)
 slider(if(flight)"Ореол лучей" else "Сияние ядра","glow")
 slider(if(flight)"От красного к синему" else "Палитра пыли","colorShift")
 controls=card()
 controls.addView(label("Камера",20f))
 slider("Центр по горизонтали","offsetX")
 slider("Центр по вертикали","offsetY")
 slider("Параллакс","parallax",70)
 slider("Дрейф камеры","motion")
 controls.addView(Switch(this).apply{
    text="Реакция на наклон"
    isChecked=p.getBoolean(prefix+"gyro",true)
    setOnCheckedChangeListener{_,v->p.edit().putBoolean(prefix+"gyro",v).apply()}
 })
 controls=card()
 controls.addView(label("Гиперпрыжок",20f))
 slider("Интенсивность","strength",85)
 slider("Длительность","duration",50)
 controls.addView(Switch(this).apply{
    text="Автоматические прыжки"
    isChecked=p.getBoolean(prefix+"auto",false)
    setOnCheckedChangeListener{_,v->p.edit().putBoolean(prefix+"auto",v).apply()}
 })
 slider("Пауза","interval",35,120)
 controls.addView(label("На рабочем столе коснись свободного места дважды. В режиме экономии автоматические прыжки отключены.",13f,accent))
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
 performance.addView(Switch(this).apply {
    text="Адаптивное разрешение"
    isChecked=p.getBoolean("adaptive",false)
    setOnCheckedChangeListener{_,v->p.edit().putBoolean("adaptive",v).apply()}
 })
 performance.addView(label("Если FPS долго ниже цели, автоматика отключит 4K до следующего появления обоев. Миниатюра работает до 25 FPS.",13f,0xffaab1cc.toInt()))
 performance.addView(label("Кадр 2160 × 3840 подгоняется под экран. Для большей плавности отключи 4K. При экономии энергии используется разрешение экрана.",13f,0xffaab1cc.toInt()))
 performance.addView(label("Двойное касание — гиперпрыжок. В режиме экономии частота снижается до 30 FPS.",13f,0xffaab1cc.toInt()))
 }
}