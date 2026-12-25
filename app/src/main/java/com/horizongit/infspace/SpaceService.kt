package com.horizongit.infspace
import android.service.wallpaper.WallpaperService
import android.view.*
import android.os.*
import android.hardware.*
import android.opengl.*
import android.content.Context
import kotlin.math.*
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
 @Volatile private var boost=0f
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
    if(!p.getBoolean("ultra",true)||power.isPowerSaveMode){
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
 private val keys=arrayOf("bright","density","colorShift","glow","scale","shape","angle","motion","detail","offsetX","offsetY")
 private val values=FloatArray(keys.size)
 private val locations=IntArray(keys.size)
 private var mode=0
 private var speed=1f
 private var refresh=0L
 private var gyroEnabled=true
 private fun readSettings(now:Long){
    if(now<refresh)return
    refresh=now+120_000_000L
    mode=p.getInt("mode",0)
    val prefix="scene$mode."
    speed=p.getInt(prefix+"speed",50)*.02f
    gyroEnabled=p.getBoolean(prefix+"gyro",true)
    keys.forEachIndexed { index,key ->
        val initial=when(key){"bright","density"->70;"motion"->0;else->50}
        values[index]=p.getInt(prefix+key,initial)*.01f
        locations[index]=GLES30.glGetUniformLocation(program,key)
    }
 }
 private val frame=object:Runnable { override fun run(){
 if(!visible || program==0)return
 val now=System.nanoTime()
 val dt=if(last==0L)0f else ((now-last)/1e9).toFloat().coerceIn(0f,.05f)
 last=now
 val fps=if(power.isPowerSaveMode)30 else p.getInt("fps",120).coerceIn(30,120)
 readSettings(now)
 boost*=exp(-dt*1.5f)
 time+=dt*(speed+boost)
 if(width<=0 || height<=0)return
 val ultra=beginScene()
 val rw=if(ultra)ultraWidth else width
 val rh=if(ultra)ultraHeight else height
 GLES30.glViewport(0,0,rw,rh)
 GLES30.glUseProgram(program)
 fun u(n:String,v:Float)=GLES30.glUniform1f(GLES30.glGetUniformLocation(program,n),v)
 u("t",time);u("warp",boost);u("mode",mode.toFloat())
 for(i in keys.indices)GLES30.glUniform1f(locations[i],values[i])
 GLES30.glUniform2f(GLES30.glGetUniformLocation(program,"res"),rw.toFloat(),rh.toFloat())
 GLES30.glUniform2f(GLES30.glGetUniformLocation(program,"tilt"),if(gyroEnabled) tiltX else 0f,if(gyroEnabled) tiltY else 0f)
 GLES30.glDrawArrays(GLES30.GL_TRIANGLES,0,3)
 if(ultra)present()
 if(!EGL14.eglSwapBuffers(display,surface)){visible=false;return}
 val elapsed=(System.nanoTime()-now)/1000000
 h.postDelayed(this,(1000L/fps-elapsed).coerceAtLeast(0))
 }}
 override fun onCreate(holder:SurfaceHolder){super.onCreate(holder);setTouchEventsEnabled(true)}
 override fun onSurfaceChanged(holder:SurfaceHolder,format:Int,w:Int,ht:Int){super.onSurfaceChanged(holder,format,w,ht)
 if(Build.VERSION.SDK_INT>=30) try{holder.surface.setFrameRate(p.getInt("fps",120).toFloat(),Surface.FRAME_RATE_COMPATIBILITY_DEFAULT)}catch(_:Exception){}
 h.post{h.removeCallbacks(frame);width=w;height=ht;release();init(holder.surface);refresh=0L;last=0;if(visible)h.post(frame)}
 }
 override fun onVisibilityChanged(v:Boolean){visible=v;sensors.unregisterListener(this)
 if(v&&p.getBoolean("scene"+p.getInt("mode",0)+".gyro",true))sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)?.let{sensors.registerListener(this,it,SensorManager.SENSOR_DELAY_GAME)}
 h.post{h.removeCallbacks(frame);refresh=0L;last=0;if(v)h.post(frame)}
 }
 override fun onTouchEvent(e:MotionEvent){if(e.action==MotionEvent.ACTION_UP){val n=SystemClock.elapsedRealtime();if(n-tap<350)boost=12f;tap=n};super.onTouchEvent(e)}
 override fun onSensorChanged(e:SensorEvent){val m=FloatArray(9);val a=FloatArray(3);SensorManager.getRotationMatrixFromVector(m,e.values);SensorManager.getOrientation(m,a);tiltX=tiltX*.9f+a[2].coerceIn(-1f,1f)*.1f;tiltY=tiltY*.9f+a[1].coerceIn(-1f,1f)*.1f}
 override fun onAccuracyChanged(s:Sensor?,a:Int){}
 override fun onSurfaceDestroyed(holder:SurfaceHolder){visible=false;sensors.unregisterListener(this);h.post{h.removeCallbacks(frame);release()};super.onSurfaceDestroyed(holder)}
 override fun onDestroy(){visible=false;sensors.unregisterListener(this);h.post{h.removeCallbacks(frame);release();thread.quitSafely()};super.onDestroy()}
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
 }
 private fun release(){if(display!=EGL14.EGL_NO_DISPLAY){if(target[0]!=0)clearTarget();fallback=false;if(program!=0)GLES30.glDeleteProgram(program);EGL14.eglMakeCurrent(display,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_CONTEXT);if(surface!=EGL14.EGL_NO_SURFACE)EGL14.eglDestroySurface(display,surface);if(context!=EGL14.EGL_NO_CONTEXT)EGL14.eglDestroyContext(display,context);EGL14.eglTerminate(display)};program=0;display=EGL14.EGL_NO_DISPLAY;surface=EGL14.EGL_NO_SURFACE;context=EGL14.EGL_NO_CONTEXT}
 }
}