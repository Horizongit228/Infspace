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
 private val frame=object:Runnable { override fun run(){
 if(!visible || program==0)return
 val now=System.nanoTime()
 val dt=if(last==0L)0f else ((now-last)/1e9).toFloat().coerceIn(0f,.05f)
 last=now
 val fps=if(power.isPowerSaveMode)30 else p.getInt("fps",120).coerceIn(30,120)
 boost*=exp(-dt*1.5f)
 time+=dt*(.15f+p.getInt("speed",50)*.025f+boost)
 GLES30.glViewport(0,0,width,height)
 GLES30.glUseProgram(program)
 fun u(n:String,v:Float)=GLES30.glUniform1f(GLES30.glGetUniformLocation(program,n),v)
 u("t",time);u("warp",boost);u("bright",p.getInt("brightness",70)/100f);u("density",p.getInt("density",70)/100f);u("colorShift",p.getInt("color",20)/100f)
 GLES30.glUniform2f(GLES30.glGetUniformLocation(program,"res"),width.toFloat(),height.toFloat())
 GLES30.glUniform2f(GLES30.glGetUniformLocation(program,"tilt"),tiltX,tiltY)
 GLES30.glDrawArrays(GLES30.GL_TRIANGLES,0,3)
 if(!EGL14.eglSwapBuffers(display,surface)){visible=false;return}
 val elapsed=(System.nanoTime()-now)/1000000
 h.postDelayed(this,(1000L/fps-elapsed).coerceAtLeast(0))
 }}
 override fun onCreate(holder:SurfaceHolder){super.onCreate(holder);setTouchEventsEnabled(true)}
 override fun onSurfaceChanged(holder:SurfaceHolder,format:Int,w:Int,ht:Int){super.onSurfaceChanged(holder,format,w,ht)
 if(Build.VERSION.SDK_INT>=30) try{holder.surface.setFrameRate(p.getInt("fps",120).toFloat(),Surface.FRAME_RATE_COMPATIBILITY_DEFAULT)}catch(_:Exception){}
 h.post{h.removeCallbacks(frame);width=w;height=ht;release();init(holder.surface);last=0;if(visible)h.post(frame)}
 }
 override fun onVisibilityChanged(v:Boolean){visible=v;sensors.unregisterListener(this)
 if(v&&p.getBoolean("gyro",true))sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)?.let{sensors.registerListener(this,it,SensorManager.SENSOR_DELAY_GAME)}
 h.post{h.removeCallbacks(frame);last=0;if(v)h.post(frame)}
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
 private fun release(){if(display!=EGL14.EGL_NO_DISPLAY){if(program!=0)GLES30.glDeleteProgram(program);EGL14.eglMakeCurrent(display,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_CONTEXT);if(surface!=EGL14.EGL_NO_SURFACE)EGL14.eglDestroySurface(display,surface);if(context!=EGL14.EGL_NO_CONTEXT)EGL14.eglDestroyContext(display,context);EGL14.eglTerminate(display)};program=0;display=EGL14.EGL_NO_DISPLAY;surface=EGL14.EGL_NO_SURFACE;context=EGL14.EGL_NO_CONTEXT}
 }
}