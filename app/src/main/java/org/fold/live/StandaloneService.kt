package org.fold.live

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.*
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.os.*
import android.view.*
import android.view.accessibility.AccessibilityEvent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import android.view.accessibility.AccessibilityWindowInfo
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.*
import androidx.savedstate.*

/** Persistent display overlays and lifecycle recovery for Fold fold rendering. */
class StandaloneService : AccessibilityService(), DisplayManager.DisplayListener, StandaloneFoldHost {
    companion object { var instance: StandaloneService? = null; private set }
    private val handler=Handler(Looper.getMainLooper())
    private var displayObserver:HandlerThread?=null
    private val displayEventAt=java.util.concurrent.atomic.AtomicLong(0L)
    private val displayUpdate=Runnable {
        val observed=displayEventAt.getAndSet(0L)
        if(instance===this && ::displays.isInitialized){
            val started=SystemClock.elapsedRealtime()
            val before=primaryKey
            HandoffStartupTrace.event("MAIN_DISPLAY_UPDATE","callback=$observed; queue=${started-observed}ms; hostAlpha=${view?.alpha}")
            updateDisplay();resumeIfUsable()
            if(before!=primaryKey)RecoveryLog.add("Overlay remap callback=$observed; main queue=${started-observed} ms; update=${SystemClock.elapsedRealtime()-started} ms; $before -> $primaryKey")
            refreshSecondary()
        }
    }
    private fun queueDisplayUpdate(){
        displays.getDisplay(0)?.let{HandoffStartupTrace.observe(it)}
        if(displayEventAt.compareAndSet(0L,SystemClock.elapsedRealtime()))handler.post(displayUpdate)
    }
    private var deferredPrimaryUpdate=false
    private var view: ComposeView?=null
    // Live Screen Mode (secondary Presentation, native inner overlay, screenshot window) was removed;
    // the Fold scene draws both panels through B8Presentation.
    fun screenshotWindowReady():Boolean=false
    fun screenshotFrameReady():Boolean=false
    private var primaryKey=""
    private var retainedPrimaryHost=false
    private var owner: OverlayOwner?=null
    private var windowContext: Context?=null
    private lateinit var wm: WindowManager
    private lateinit var displays: DisplayManager
    private var config by mutableStateOf(Configuration())
    private var image by mutableStateOf<Bitmap?>(null)
    private var frameBounds by mutableStateOf(Rect())
    private var capturedWindow=-1
    private val liveVeil=true
    private var transientOffStarted=0L
    private var sourceWasFresh=false
    private var active=false
    private var strength=0f
    private var generation=0
    private var pending=false
    private val captureGate=CaptureGate()
    private var captureQueued=false
    private var screenWidth by mutableIntStateOf(0)
    private var screenHeight by mutableIntStateOf(0)
    private val history=ArrayDeque<String>()
    var status="Service starting"; private set
    private fun note(message:String){status=message;history.addLast("${SystemClock.uptimeMillis()} $message");while(history.size>50)history.removeFirst()}
    private val captureTask=Runnable { captureQueued=false }
    private val screenReceiver=object:BroadcastReceiver(){override fun onReceive(c:Context,i:Intent){
        RecoveryLog.add("Overlay received ${i.action}")
        if(i.action==Intent.ACTION_SCREEN_OFF){GlassFrames.suspendCapture();owner?.registry?.currentState=Lifecycle.State.CREATED;clearUnavailableEffect()}
        else if(i.action==Intent.ACTION_USER_PRESENT){
            // Recreate the composition after unlock: old window IDs and stopped frame clocks are invalid.
            handler.postDelayed({if(instance===this@StandaloneService && settings().getBoolean("enabled",false)){restart();RecoveryLog.add("Overlay rebuilt after unlock")}},150)
        } else {updateDisplay();resumeIfUsable()}
    }}
    private fun motionUsable()=RuntimeConsent.ready(this) && getSystemService(PowerManager::class.java).isInteractive && !getSystemService(KeyguardManager::class.java).isKeyguardLocked
    private val motionListener=LiveAngles.Listener { value,_ -> MotionGlass.angle(value);if(settings().getBoolean("motion_glass",false) || settings().getBoolean("motion_glass_cover_enabled",false))MotionGlass.refresh(this,motionUsable()) }
    private fun usable()=RuntimeConsent.ready(this) && ::displays.isInitialized && displays.getDisplay(Display.DEFAULT_DISPLAY)?.state==Display.STATE_ON && !getSystemService(KeyguardManager::class.java).isKeyguardLocked()
    private val runtimeSettings by lazy { RuntimeSettings.get(this) }
    private fun settings()=runtimeSettings
    override fun onServiceConnected(){
        instance=this;RecoveryLog.init(this);RecoveryLog.add("Accessibility service connected");handler.post(sourceGuard);displays=getSystemService(DisplayManager::class.java);LiveAngles.add(motionListener)
        // Observe delivery independently of main-thread rendering; coalesce bursts into one update.
        displayObserver=HandlerThread("fold-overlay-display").also{it.start()}
        displays.registerDisplayListener(this,Handler(displayObserver!!.looper))
        registerReceiver(screenReceiver,IntentFilter().apply {addAction(Intent.ACTION_SCREEN_OFF);addAction(Intent.ACTION_SCREEN_ON);addAction(Intent.ACTION_USER_PRESENT)},Context.RECEIVER_NOT_EXPORTED)
        restart()
    }
    fun restart(){
        deferredPrimaryUpdate=false
        retainedPrimaryHost=false
        removeHost()
        if(!RuntimeConsent.ready(this) || !settings().getBoolean("enabled",false)){note("Off — turn on Enable fold animation");return}
        runCatching { startForegroundService(Intent(this, FoldBackgroundService::class.java)) }.onFailure { note("Open Fold Live and tap Start background animation") }
        B8Presentation.prepareGlass(this)
        val display=displays.getDisplay(Display.DEFAULT_DISPLAY)?:return
        primaryKey=primaryHostKey(display)
        val context=createDisplayContext(display).createWindowContext(WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,null)
        windowContext=context;wm=context.getSystemService(WindowManager::class.java)
        config=Configuration(context.resources.configuration)
        val bounds=wm.currentWindowMetrics.bounds;screenWidth=bounds.width();screenHeight=bounds.height()
        val lifecycle=OverlayOwner();owner=lifecycle
        lifecycle.registry.currentState=Lifecycle.State.CREATED
        val compose=ComposeView(context);view=compose;compose.alpha=0f
        // The host's root surface is registered as a capture exclusion: Fold captures leave Fold Live's own layers out.
        compose.viewTreeObserver.addOnPreDrawListener{
            runCatching{
                val root=View::class.java.getDeclaredMethod("getViewRootImpl").invoke(compose)
                val sc=root.javaClass.getMethod("getSurfaceControl").invoke(root) as android.view.SurfaceControl
                if(sc.isValid)GlassFrames.surface(compose,sc)
            }
            true
        }
        compose.post(object:Runnable{override fun run(){
            if(view!==compose||!compose.isAttachedToWindow)return
            val registered=runCatching{
                val root=View::class.java.getDeclaredMethod("getViewRootImpl").invoke(compose)
                val sc=root.javaClass.getMethod("getSurfaceControl").invoke(root) as android.view.SurfaceControl
                if(!sc.isValid)throw IllegalStateException("Overlay root not ready")
                GlassFrames.surface(compose,sc)
            }.isSuccess
            if(!registered)compose.postDelayed(this,100)
        }})
        compose.importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        compose.setViewTreeLifecycleOwner(lifecycle);compose.setViewTreeSavedStateRegistryOwner(lifecycle)
        compose.setContent {
            CompositionLocalProvider(LocalConfiguration provides config) {
                Box(Modifier.fillMaxSize()){ FoldLiveShade() }
            }
        }
        val lp=WindowManager.LayoutParams(-1,-1,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,PixelFormat.TRANSLUCENT)
        lp.gravity=Gravity.TOP or Gravity.LEFT;lp.setFitInsetsTypes(0)
        lp.layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        lp.title="Fold Live"
        try {wm.addView(compose,lp);resumeIfUsable();requestCapture();note("Ready — Fold Live running")}
        catch(e:Exception){removeHost();note("Could not attach overlay: ${e.javaClass.simpleName}")}
    }
    private fun resumeIfUsable(){if(usable()){GlassFrames.resumeCapture();owner?.registry?.currentState=Lifecycle.State.RESUMED}}
    override fun onMovement(){requestCapture()}
    // The host never draws the animation any more (the Fold scene does): it stays transparent.
    override fun onFrame(active:Boolean,strength:Float){this.active=active;this.strength=strength}
    fun clearUnavailableEffect(){
        MotionGlass.stop()
        CoverBridge.clear();transientOffStarted=0L
        hide();strength=0f;generation++;pending=false;image=null
    }
    private val sourceGuard=object:Runnable {override fun run(){
        if(deferredPrimaryUpdate)updateDisplay("resolved remap retry")
        // SCREEN_ON may arrive before keyguard unlock; retry independently of broadcasts.
        if(settings().getBoolean("enabled",false))resumeIfUsable()
        MotionGlass.refresh(this@StandaloneService,motionUsable())
        val fresh=LiveAngles.fresh()
        if(!fresh && (active || sourceWasFresh)){hide();note("Effect paused — waiting for fresh angles; see handoff trace for display hold")}
        sourceWasFresh=fresh
        refreshSecondary()
        B8PipelineWarmup.tick(this@StandaloneService,B8Presentation.ownsRendering())
        handler.postDelayed(this,250)
    }}
    private fun hide(){HandoffStartupTrace.event("HOST_HIDE","active=$active; fresh=${LiveAngles.fresh()}; allowed=${LiveAngles.effectAllowed}");view?.alpha=0f;active=false;handler.removeCallbacks(captureTask);captureQueued=false}
    override fun onAccessibilityEvent(event:AccessibilityEvent)=Unit
    private fun requestCapture()=Unit // Retained host callback; this release never captures pixels.
    private fun updateDisplay(reason:String="display callback"){
        if(view==null)return
        val display=displays.getDisplay(0)?:return
        // OFF snapshots may contain the previous panel's dimensions. Keep the prepared
        // live host until ON, then adapt it instead of compiling a new renderer.
        val liveRetention=LiveHostRetentionPolicy.eligible(
            settings().getBoolean("dual",false),settings().getBoolean("debug_mode",false),
            settings().getString("animation_mode",AnimationModePolicy.DEFAULT)==AnimationModePolicy.DEFAULT,
            LiveAngles.fresh(),LiveAngles.effectAllowed,
            getSystemService(KeyguardManager::class.java).isKeyguardLocked)
        if(liveRetention && display.state!=Display.STATE_ON)return
        // B8 owns the visible scene. Do not rebuild its hidden legacy host for an
        // intermediate unknown identity; the next resolved display event updates it.
        if((B8Presentation.ownsRendering()||deferredPrimaryUpdate)&&!PanelIdentityPolicy.known(displayIdentity(display))){deferredPrimaryUpdate=true;return}
        deferredPrimaryUpdate=false
        if(primaryHostKey(display)!=primaryKey){
            val size=android.graphics.Point();CoverBridge.size(display,size)
            val screenshotRetain=false // retired Live screenshot route
            val retain=liveRetention
            if(!retain){RecoveryLog.add("Primary physical panel changed; rebuilding overlay");restart();return}
            // D0's window context follows D0. Keep its composition, exclusion surface and
            // capture client alive while swapping panel geometry; tearing them down here
            // used to add a second startup after the cover was already reported ON.
            if(minOf(size.x,size.y).toFloat()/maxOf(size.x,size.y)<=.7f)CoverStartupTrace.begin("retained host; ${primaryKey} -> ${physicalKey(display)}; physical=${displayIdentity(display)}; state=${display.state}; size=${size.x}x${size.y}; r=${display.rotation}")
            RecoveryLog.add(if(screenshotRetain)"Screenshot remap: retained primary overlay and composition" else "Live handoff: retained prepared primary host; shader/composition reused; destination=${size.x}x${size.y}; trigger=$reason")
            HandoffStartupTrace.event("HOST_REMAP","realSize=${size.x}x${size.y}; mode=${display.mode.physicalWidth}x${display.mode.physicalHeight}; alpha=${view?.alpha}")
            primaryKey=primaryHostKey(display)
            retainedPrimaryHost=true
            if(liveRetention)CoverBridge.prepare(display)
            screenWidth=size.x;screenHeight=size.y
            config=Configuration(windowContext!!.resources.configuration)
            if(screenshotRetain)GlassFrames.requestFreshCapture() else GlassFrames.primaryChanged(display)
            view?.requestLayout()
            resumeIfUsable()
            return
        }
        val next=Configuration(windowContext!!.resources.configuration)
        val bounds=if(retainedPrimaryHost){val size=android.graphics.Point();CoverBridge.size(display,size);Rect(0,0,size.x,size.y)} else wm.currentWindowMetrics.bounds
        if(screenWidth!=bounds.width()||screenHeight!=bounds.height()){
            screenWidth=bounds.width();screenHeight=bounds.height();generation++;pending=false;image=null;if(!retainedPrimaryHost)view?.alpha=0f
        }
        // Keep the composition alive: Fold retains its timeline and both snapshot-morph images.
        config=next;requestCapture()
    }
    override fun onConfigurationChanged(newConfig:Configuration){super.onConfigurationChanged(newConfig);updateDisplay("configuration callback")}
    override fun onDisplayChanged(id:Int){queueDisplayUpdate()}
    override fun onDisplayAdded(id:Int){queueDisplayUpdate()}
    override fun onDisplayRemoved(id:Int){queueDisplayUpdate()}
    private fun removeHost(){
        generation++;pending=false;hide();FoldBridgeActivity.cancel()
        owner?.registry?.currentState=Lifecycle.State.DESTROYED
        view?.let {GlassFrames.surface(it,null);it.disposeComposition();runCatching {wm.removeViewImmediate(it)}}
        view=null;owner=null;image=null;windowContext=null
    }
    // No secondary windows any more: the Fold scene (B8Presentation) owns both panels.
    fun secondaryReady():Boolean=false
    fun requestSecondaryRefresh(){}
    fun refreshSecondary(){GlassFrames.configure(this)}
    private fun displayIdentity(d:Display?):String=PanelIdentity.identity(d)
    private fun primaryHostKey(d:Display)="${displayIdentity(d)}:${physicalKey(d)}"
    private fun physicalKey(d:Display)="${d.displayId}:${d.mode.physicalWidth}x${d.mode.physicalHeight}"
    private fun displayReport()=if(!::displays.isInitialized)"unavailable" else (displays.displays.toList()+displays.getDisplays("com.samsung.android.hardware.display.category.BUILTIN").toList()).distinctBy{it.displayId}.joinToString("; "){d->
        "id=${d.displayId} state=${d.state} mode=${d.mode.physicalWidth}x${d.mode.physicalHeight} rotation=${d.rotation}"
    }
    fun screenshotReport()="Fold Live ${BuildConfig.VERSION_NAME} · animation report\n${LiveAngles.handoffStatus}\n${IncomingGhostDiagnostic.report()}\n${B8Presentation.report()}\n${FolioHomeSnapshot.status}\n${GlassFrames.status}\n${GlassFrames.pipelineReport()}\nDisplays: ${displayReport()}\nSoftware observations only; not optical proof.\n${LiveAngles.screenshotTrace}"
    fun report(includeHealthHistory:Boolean=true)="Fold Live ${BuildConfig.VERSION_NAME}\nSelectable glass / live angles\n${Build.MODEL} / Android ${Build.VERSION.RELEASE}\n$status\n${LiveAngles.status}\n${FoldAwakeDefault.status}\n${FoldAwakeGuard.status}\n${RotationMigration.status}\nBackground service: ${FoldBackgroundService.running}\n${FoldBackgroundService.connectionReport()}\nReader connection: ${LiveAngles.readerDiagnostics}\n${LiveAngles.latencyReport()}\nAngle age: ${LiveAngles.ageMs()} ms\nHinge jitter tolerance: ${HingeJitterSettings.degrees(getSharedPreferences("standalone",0))}°\n${LiveAngles.closedHingeReport}\n${LiveAngles.hingePauseReport}\n${FoldDiagnostics.report()}\nHandoff path: coordinated app snapshots (Fold scene)\nBridge trace: ${LiveAngles.bridgeTrace}\n${LiveAngles.b8StartGates}\n${AdaptiveResolution.report()}\n${B8Presentation.report()}\nCoordinated glass: display-vsync paced, seamless refresh request up to 120 Hz (same as Live); actual submitted/callback FPS measured per session; inner left black through 60°, fade 60–85°; feather across first fifth of right half; animation starts at current hinge pose; no speed/time cutoff\nSmoothing: ${FrameSmoothing.DEFAULT_MS} ms (fixed); effect resolution: ${RenderQuality.resolution(settings().getInt(GlassEffectSettings.RESOLUTION_KEY,RenderQuality.DEFAULT_RESOLUTION))}% per dimension\nMode: ${if(AnimationModePolicy.blackFade(settings().getString("animation_mode",AnimationModePolicy.DEFAULT),settings().getBoolean("debug_mode",false))) "Debug black fade" else "Projected glass"}\n${LiveAngles.handoffStatus}\n${LiveAngles.handoffFade}\n${LiveAngles.rotationHold}\n${LiveAngles.continuityStatus}\n${InnerDecorRecovery.apiStatus}\n${InnerDecorRecovery.status}\n${LiveAngles.continuityTrace}\nSaved handoff angle: ${HandoffSettings.angle(settings().getFloat("handoff_angle",HandoffSettings.DEFAULT))}°\nScreen placement: ${if(true) "V2 Window Reveal" else "Original"}\nCover startup easing: ${settings().getBoolean("startup_easing",true)}\nCover early stretch (%): ${settings().getFloat("early_stretch",2.7f)*100f/3f}; enhanced end=${settings().getBoolean("enhanced_end_stretch",true)}; end stretch=${settings().getFloat("end_stretch",1.25f)*100f}%\nInner startup easing: ${settings().getBoolean("inner_startup_easing",true)}; early stretch=${settings().getFloat("inner_early_stretch",.9f)*100f/3f}%; enhanced end=${settings().getBoolean("inner_enhanced_end_stretch",true)}; end stretch=${settings().getFloat("inner_end_stretch",.6f)*100f}%\nVertical compression: cover=${settings().getFloat("cover_vertical_compression",.9f)*100f}%; inner=${settings().getFloat("inner_vertical_compression",.4f)*100f}%\nAA method: ${settings().getInt("antialias_method_v2",0)} (0=lightweight, 1=edge post-process, 2=4x buffer); enabled=${settings().getBoolean("antialias_enabled",true)}; strength=${settings().getFloat("antialias_strength",.35f)}\nGlass strength: ${settings().getFloat("intensity",RenderQuality.DEFAULT_GLASS)*100f}%; blur amount: ${RenderQuality.blur(settings().getFloat("blur_strength",RenderQuality.DEFAULT_BLUR))}\nGlass: ${GlassFrames.status}\n${GlassFrames.pipelineReport()}\n${MotionGlass.report()}\n${FolioHomeSnapshot.status}\n${FoldWakeConnection.report()}\n${ClosureDiagnostics.report()}\n${LiveAngles.screenshotTrace}\nDisplays: ${displayReport()}\nWindowed Glass: "+settings().getBoolean(HandoffVisualPolicy.KEY,false)+"; applied at session start\nSaved animation: ${AnimationModePolicy.label(settings().getString("animation_mode",AnimationModePolicy.DEFAULT))}\n${HandoffStartupTrace.report()}\nLegacy cover trace (geometry-based; may misclassify remaps):\n${CoverStartupTrace.report()}\n${FrameTelemetry.report(SystemClock.elapsedRealtimeNanos())}\nStrength: $strength\n"+history.joinToString("\n")+"\nLifecycle / connection events:\n"+RecoveryLog.report()+(if(includeHealthHistory)"\n24-hour health samples (app process only):\n"+HealthTrace.report(this) else "")
    override fun onInterrupt(){hide();image=null;note("Feedback interrupted — overlay remains attached")}
    override fun onDestroy(){B8Presentation.clear("service destroyed");LiveAngles.remove(motionListener);MotionGlass.stop();removeHost();if(::displays.isInitialized)displays.unregisterDisplayListener(this);displayObserver?.quitSafely();displayObserver=null;runCatching {unregisterReceiver(screenReceiver)};handler.removeCallbacksAndMessages(null);instance=null;super.onDestroy()}
}
internal class OverlayOwner:LifecycleOwner,SavedStateRegistryOwner {
    val registry=LifecycleRegistry(this)
    private val controller=SavedStateRegistryController.create(this)
    override val lifecycle:Lifecycle get()=registry
    override val savedStateRegistry:SavedStateRegistry get()=controller.savedStateRegistry
    init {controller.performAttach();controller.performRestore(null)}
}
