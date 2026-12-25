package com.horizongit.infspace
import android.service.wallpaper.WallpaperService
import android.view.*
import android.os.*
import android.hardware.*
import android.opengl.*
import android.content.Context
import kotlin.math.*
// Shared by the wallpaper and the live preview. Only visible time advances.
internal class JumpClock {
    @Volatile private var requested=false
    var progress=0f
        private set
    var boost=0f
        private set
    private var idle=0f
    private var active=false
    private var duration=3f
    fun trigger(){requested=true}
    fun step(dt:Float, length:Int, interval:Int, strength:Int){
        idle+=dt
        val start=requested || (interval>0 && idle>=interval)
        requested=false
        if(!active && start){
            duration=1.8f+.036f*length
            active=true
            progress=0f
        }
        if(!active)return
        progress=(progress+dt/duration).coerceAtMost(1f)
        val x=min(progress/.37f,(1f-progress)/.63f).coerceIn(0f,1f)
        boost=.12f*strength*x*x*(3f-2f*x)
        if(progress>=1f){active=false;idle=0f}
    }
}
class SpaceService: WallpaperService() {
 override fun onCreateEngine(): Engine = Flight()
 inner class Flight: Engine(), SensorEventListener {
 private val p=getSharedPreferences("space",0)
 private val thread=HandlerThread("SpaceGL").apply{start()}
 private val h=Handler(thread.looper)
 private val sensors=getSystemService(Context.SENSOR_SERVICE) as SensorManager
 private val power=getSystemService(Context.POWER_SERVICE) as PowerManager
 @Volatile private var visible=false
 @Volatile private var tiltX=0f
 @Volatile private var tiltY=0f
 private val jump=JumpClock()
 private var lengthSetting=50
 private var intervalSetting=0
 private var strengthSetting=85
 private var phaseLoc=0
 private var tap=0L
 private var display=EGL14.EGL_NO_DISPLAY
 private var context=EGL14.EGL_NO_CONTEXT
 private var surface=EGL14.EGL_NO_SURFACE
 private var program=0
 private var width=1
 private var height=1
 private var time=0f
 private var last=0L
 private val target=IntArray(1)
 private val pixels=IntArray(1)
 private var fallback=false
 private val ultraWidth get()=if(height>=width)2160 else 3840
 private val ultraHeight get()=if(height>=width)3840 else 2160

 private fun clearTarget(){
    GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,0)
    GLES30.glDeleteFramebuffers(1,target,0)
    GLES30.glDeleteRenderbuffers(1,pixels,0)
    pixels[0]=0
    target[0]=0
 }

 private fun beginScene():Boolean{
    if(!wantUltra||saving||limited){
        if(target[0]!=0) clearTarget()
        return false
    }
    if(fallback)return false
    if(target[0]==0){
        GLES30.glGenRenderbuffers(1,pixels,0)
        GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER,pixels[0])
        GLES30.glRenderbufferStorage(GLES30.GL_RENDERBUFFER,GLES30.GL_RGBA8,ultraWidth,ultraHeight)
        GLES30.glGenFramebuffers(1,target,0)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,target[0])
        GLES30.glFramebufferRenderbuffer(GLES30.GL_FRAMEBUFFER,GLES30.GL_COLOR_ATTACHMENT0,GLES30.GL_RENDERBUFFER,pixels[0])
        if(GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)!=GLES30.GL_FRAMEBUFFER_COMPLETE ||
            GLES30.glGetError()!=GLES30.GL_NO_ERROR){
            clearTarget()
            fallback=true
            return false
        }
    }else GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,target[0])
    return true
 }

 // Crop symmetrically to the wallpaper surface without stretching the stars.
 private fun present(){
    val scale=min(ultraWidth.toDouble()/width,ultraHeight.toDouble()/height)
    val x=((ultraWidth-width*scale)/2).roundToInt()
    val y=((ultraHeight-height*scale)/2).roundToInt()
    GLES30.glBindFramebuffer(GLES30.GL_DRAW_FRAMEBUFFER,0)
    GLES30.glBlitFramebuffer(x,y,ultraWidth-x,ultraHeight-y,0,0,width,height,
        GLES30.GL_COLOR_BUFFER_BIT,GLES30.GL_LINEAR)
    GLES30.glBindFramebuffer(GLES30.GL_READ_FRAMEBUFFER,0)
    if(GLES30.glGetError()!=GLES30.GL_NO_ERROR){
        clearTarget()
        fallback=true
    }
 }
 private val keys=arrayOf("bright","density","colorShift","glow","scale","shape","angle","motion","detail","offsetX","offsetY","accent","depth","aurora","parallax")
 private val values=FloatArray(keys.size)
 private val locations=IntArray(keys.size)
 private var mode=0
 private var speed=1f
 private var refresh=0L
 private var gyroEnabled=true
 private var saving=false
 private var wantUltra=true
 private var adaptive=false
 private var limited=false
 private var fps=120
 private var nextFrame=0L
 private var sampleStart=0L
 private var frames=0
 private var slowWindows=0
 private var timeLoc=0
 private var warpLoc=0
 private var tiltLoc=0
 private var sizeLoc=0
 private var modeLoc=0
 private var requestRate=0
 private val clock by lazy { Choreographer.getInstance() }
 private fun readSettings(now:Long){
    if(now<refresh)return
    refresh=now+250_000_000L
    saving=power.isPowerSaveMode
    wantUltra=p.getBoolean("ultra",true)
    adaptive=p.getBoolean("adaptive",false)
    fps=if(saving)30 else p.getInt("fps",120).coerceIn(30,120)
    if(!adaptive || !wantUltra || requestRate!=fps) limited=false
    if(requestRate!=fps && Build.VERSION.SDK_INT>=30){
        runCatching { surfaceHolder.surface.setFrameRate(fps.toFloat(),Surface.FRAME_RATE_COMPATIBILITY_DEFAULT) }
    }
    requestRate=fps
    mode=p.getInt("mode",0)
    val prefix="scene$mode."
    lengthSetting=p.getInt(prefix+"duration",50)
    intervalSetting=if(p.getBoolean(prefix+"auto",false)&&!saving) p.getInt(prefix+"interval",35).coerceAtLeast(10) else 0
    strengthSetting=p.getInt(prefix+"strength",85)
    speed=p.getInt(prefix+"speed",50)*.02f
    gyroEnabled=p.getBoolean(prefix+"gyro",true)
    keys.forEachIndexed { index,key ->
        val initial=when(key){"bright","density"->70;"motion"->0;"accent","depth","aurora"->55;"parallax"->70;else->50}
        values[index]=p.getInt(prefix+key,initial)*.01f

    }
 }
 private val frame=object:Choreographer.FrameCallback { override fun doFrame(now:Long){
 if(!visible || program==0)return
 readSettings(now)
 val interval=1_000_000_000L/fps
 if(now+750_000L<nextFrame){clock.postFrameCallback(this);return}
 nextFrame=if(nextFrame==0L || now-nextFrame>interval/2)now+interval else nextFrame+interval
 if(last==0L){sampleStart=now;frames=0;slowWindows=0}
 frames++
 if(now-sampleStart>=2_000_000_000L){
    val actual=frames*1e9/(now-sampleStart)
    slowWindows=if(actual<fps*.81 && !saving && wantUltra)slowWindows+1 else 0
    if(adaptive && slowWindows>=2)limited=true
    frames=0
    sampleStart=now
 }
 val dt=if(last==0L)0f else ((now-last)/1e9).toFloat().coerceIn(0f,.05f)
 last=now
 jump.step(dt,lengthSetting,intervalSetting,strengthSetting)
 time+=dt*(speed+jump.boost)
 if(width<=0 || height<=0)return
 val ultra=beginScene()
 val rw=if(ultra)ultraWidth else width
 val rh=if(ultra)ultraHeight else height
 GLES30.glViewport(0,0,rw,rh)
 GLES30.glUseProgram(program)
 GLES30.glUniform1f(timeLoc,time)
 GLES30.glUniform1f(warpLoc,jump.boost)
 GLES30.glUniform1f(phaseLoc,jump.progress)
 GLES30.glUniform1f(modeLoc,mode.toFloat())
  for(i in keys.indices)GLES30.glUniform1f(locations[i],values[i])
 GLES30.glUniform2f(sizeLoc,rw.toFloat(),rh.toFloat())
 GLES30.glUniform2f(tiltLoc,if(gyroEnabled) tiltX else 0f,if(gyroEnabled) tiltY else 0f)
 if(ultra){
    val cover=min(rw.toDouble()/width,rh.toDouble()/height)
    val x=max(0,((rw-width*cover)/2).roundToInt()-1)
    val y=max(0,((rh-height*cover)/2).roundToInt()-1)
    GLES30.glEnable(GLES30.GL_SCISSOR_TEST)
    GLES30.glScissor(x,y,rw-2*x,rh-2*y)
 }
 GLES30.glDrawArrays(GLES30.GL_TRIANGLES,0,3)
 if(ultra){GLES30.glDisable(GLES30.GL_SCISSOR_TEST);present()}
 if(!EGL14.eglSwapBuffers(display,surface)){visible=false;return}
 if(visible)clock.postFrameCallback(this)
 }}
 override fun onCreate(holder:SurfaceHolder){super.onCreate(holder);setTouchEventsEnabled(true)}
 override fun onSurfaceChanged(holder:SurfaceHolder,format:Int,w:Int,ht:Int){super.onSurfaceChanged(holder,format,w,ht)
 if(Build.VERSION.SDK_INT>=30) try{holder.surface.setFrameRate(p.getInt("fps",120).toFloat(),Surface.FRAME_RATE_COMPATIBILITY_DEFAULT)}catch(_:Exception){}
 h.post{clock.removeFrameCallback(frame);width=w;height=ht;release();init(holder.surface);refresh=0L;last=0;nextFrame=0L;limited=false;requestRate=0;if(visible)clock.postFrameCallback(frame)}
 }
 override fun onVisibilityChanged(v:Boolean){visible=v;sensors.unregisterListener(this)
 if(v&&p.getBoolean("scene"+p.getInt("mode",0)+".gyro",true))sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)?.let{sensors.registerListener(this,it,SensorManager.SENSOR_DELAY_GAME)}
 h.post{clock.removeFrameCallback(frame);refresh=0L;last=0;nextFrame=0L;limited=false;requestRate=0;if(v)clock.postFrameCallback(frame)}
 }
 override fun onTouchEvent(e:MotionEvent){if(e.action==MotionEvent.ACTION_UP){val n=SystemClock.elapsedRealtime();if(n-tap in 45L..350L){jump.trigger();tap=0L}else tap=n};super.onTouchEvent(e)}
 private val m=FloatArray(9)
 private val a=FloatArray(3)
 override fun onSensorChanged(e:SensorEvent){SensorManager.getRotationMatrixFromVector(m,e.values);SensorManager.getOrientation(m,a);tiltX=tiltX*.9f+a[2].coerceIn(-1f,1f)*.1f;tiltY=tiltY*.9f+a[1].coerceIn(-1f,1f)*.1f}
 override fun onAccuracyChanged(s:Sensor?,a:Int){}
 override fun onSurfaceDestroyed(holder:SurfaceHolder){visible=false;sensors.unregisterListener(this);h.post{clock.removeFrameCallback(frame);release()};super.onSurfaceDestroyed(holder)}
 override fun onDestroy(){visible=false;sensors.unregisterListener(this);h.post{clock.removeFrameCallback(frame);release();thread.quitSafely()};super.onDestroy()}
 private fun init(window:Surface){
 display=EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
 check(EGL14.eglInitialize(display,IntArray(2),0,IntArray(2),0))
 val configs=arrayOfNulls<EGLConfig>(1)
 check(EGL14.eglChooseConfig(display,intArrayOf(EGL14.EGL_RENDERABLE_TYPE,0x40,EGL14.EGL_SURFACE_TYPE,EGL14.EGL_WINDOW_BIT,EGL14.EGL_RED_SIZE,8,EGL14.EGL_GREEN_SIZE,8,EGL14.EGL_BLUE_SIZE,8,EGL14.EGL_NONE),0,configs,0,1,IntArray(1),0))
 val cfg=configs[0]!!
 context=EGL14.eglCreateContext(display,cfg,EGL14.EGL_NO_CONTEXT,intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION,3,EGL14.EGL_NONE),0)
 surface=EGL14.eglCreateWindowSurface(display,cfg,window,intArrayOf(EGL14.EGL_NONE),0)
 check(EGL14.eglMakeCurrent(display,surface,surface,context))
 EGL14.eglSwapInterval(display,1)
 fun shader(type:Int,src:String):Int{val s=GLES30.glCreateShader(type);GLES30.glShaderSource(s,src);GLES30.glCompileShader(s);val ok=IntArray(1);GLES30.glGetShaderiv(s,GLES30.GL_COMPILE_STATUS,ok,0);check(ok[0]!=0){GLES30.glGetShaderInfoLog(s)};return s}
 val vs=shader(GLES30.GL_VERTEX_SHADER,"#version 300 es\nvoid main(){vec2 p=vec2(float((gl_VertexID<<1)&2),float(gl_VertexID&2));gl_Position=vec4(p*2.0-1.0,0,1);}")
 val fs=shader(GLES30.GL_FRAGMENT_SHADER,assets.open("space.frag").bufferedReader().use{it.readText()})
 program=GLES30.glCreateProgram();GLES30.glAttachShader(program,vs);GLES30.glAttachShader(program,fs);GLES30.glLinkProgram(program);val ok=IntArray(1);GLES30.glGetProgramiv(program,GLES30.GL_LINK_STATUS,ok,0);check(ok[0]!=0){GLES30.glGetProgramInfoLog(program)};GLES30.glDeleteShader(vs);GLES30.glDeleteShader(fs)
 keys.forEachIndexed { index,key -> locations[index]=GLES30.glGetUniformLocation(program,key) }
 timeLoc=GLES30.glGetUniformLocation(program,"t")
 phaseLoc=GLES30.glGetUniformLocation(program,"progress")
 warpLoc=GLES30.glGetUniformLocation(program,"warp")
 modeLoc=GLES30.glGetUniformLocation(program,"mode")
 sizeLoc=GLES30.glGetUniformLocation(program,"res")
 tiltLoc=GLES30.glGetUniformLocation(program,"tilt")
 }
 private fun release(){if(display!=EGL14.EGL_NO_DISPLAY){if(target[0]!=0)clearTarget();fallback=false;if(program!=0)GLES30.glDeleteProgram(program);EGL14.eglMakeCurrent(display,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_CONTEXT);if(surface!=EGL14.EGL_NO_SURFACE)EGL14.eglDestroySurface(display,surface);if(context!=EGL14.EGL_NO_CONTEXT)EGL14.eglDestroyContext(display,context);EGL14.eglTerminate(display)};program=0;display=EGL14.EGL_NO_DISPLAY;surface=EGL14.EGL_NO_SURFACE;context=EGL14.EGL_NO_CONTEXT}
 }
}