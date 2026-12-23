package org.fold.live.experimental.b8;

import android.os.*;
import android.view.SurfaceControl;
import java.io.File;
import java.util.concurrent.*;

/** Owned, parentless roots. App-produced buffers keep moving during window remaps.
 * No display capture and no mirror graph. Missing mapping retains both old roots.
 * Guards cover outside the panel buffer; they do not prove correct physical routing.
 */
// The controller selects this implementation only when supported() is true.
@android.annotation.TargetApi(35)
final class LiveB8Scene {
 private final SurfaceControl[] roots=new SurfaceControl[2],guards=new SurfaceControl[2];
 private final String[] ids=new String[2];
 private final int[] stacks=new int[2],widths=new int[2],heights=new int[2],rotations=new int[2];
 private final ScheduledExecutorService watchdog=Executors.newSingleThreadScheduledExecutor();
 private final long started=SystemClock.elapsedRealtime();
 private volatile long lease=started;
 private volatile boolean closed;
 private boolean removing,mappingReady,mappingPending,observationValid=true;private long mappingSerial;
 /** Longest wait for Android to detach the panels after DisplayInfo announced the exchange. */
 private static final long ROUTE_WAIT_MS=60;
 /** DisplayInfo can still show the old pair for a moment after the panels were detached. */
 private static final long STALE_INFO_MS=300;
 /** Set once this phone has logged a panel change; without those lines the exchange follows DisplayInfo alone. */
 private static volatile boolean routingSeen;
 private final java.util.function.Consumer<String> log;
 private PanelRouting routing;private java.lang.Process routingLog;
 private long routeWaitSince,routedAt;
 static boolean supported(){return Build.VERSION.SDK_INT>=35;}
 private static void stack(SurfaceControl.Transaction t,SurfaceControl s,int stack)throws Exception{
  SurfaceControl.Transaction.class.getMethod("setLayerStack",SurfaceControl.class,int.class).invoke(t,s,stack);
 }
 LiveB8Scene(File unused,LiveB8Power power,java.util.function.Consumer<String> log)throws Exception{
  this.log=log;
  try(SurfaceControl.Transaction t=new SurfaceControl.Transaction()){
   for(int n=0;n<2;n++){
    Object i=power.info(n);ids[n]=LiveB8Power.physical(i);stacks[n]=LiveB8Power.number(i,"layerStack");
    widths[n]=LiveB8Power.number(i,"logicalWidth");heights[n]=LiveB8Power.number(i,"logicalHeight");rotations[n]=LiveB8Power.number(i,"rotation");
    SurfaceControl.Builder b=new SurfaceControl.Builder().setName("FoldB8MovingRoot_"+n);
    SurfaceControl.Builder.class.getMethod("setContainerLayer").invoke(b);roots[n]=b.build();
    stack(t,roots[n],stacks[n]);t.setLayer(roots[n],2147483646).setVisibility(roots[n],false);
   }
   if(!SceneMapping.complete(ids[0],stacks[0],ids[1],stacks[1],ids[0],ids[1]))throw new IllegalStateException("Ambiguous initial scene mapping");
   int extent=Math.max(Math.max(widths[0],heights[0]),Math.max(widths[1],heights[1]));
   for(int n=0;n<2;n++){
    SurfaceControl.Builder b=new SurfaceControl.Builder().setName("FoldB8OpaqueGuard_"+n).setParent(roots[n]);
    SurfaceControl.Builder.class.getMethod("setColorLayer").invoke(b);guards[n]=b.build();
    SurfaceControl.Transaction.class.getMethod("setColor",SurfaceControl.class,float[].class).invoke(t,guards[n],new float[]{0,0,0});
    t.setCrop(guards[n],new android.graphics.Rect(0,0,extent,extent)).setLayer(guards[n],0).setOpaque(guards[n],true).setVisibility(guards[n],true);
   }
   mappingPending=true;
   t.addTransactionCompletedListener(Runnable::run,stats->{synchronized(this){if(!removing&&mappingSerial==0){mappingReady=true;mappingPending=false;}}}).apply();
  }catch(Exception e){close();throw e;}
  followRouting();
  watchdog.scheduleWithFixedDelay(()->{long now=SystemClock.elapsedRealtime();if(now-lease>750||now-started>=30000)close();},100,100,TimeUnit.MILLISECONDS);
 }
 /** Exchanges the two pictures while Android keeps both panels detached: only then can neither panel show the wrong one. */
 private void followRouting(){
  routing=new PanelRouting(ids[0],stacks[0],ids[1],stacks[1],SystemClock.uptimeMillis());
  final java.lang.Process child;
  try{child=new ProcessBuilder("logcat","-v","monotonic","-T","1","DisplayDevice:I","SurfaceComposerClient:I","*:S").redirectErrorStream(true).start();}
  catch(Exception unavailable){log.accept("PANEL_ROUTING unavailable: "+unavailable);return;}
  routingLog=child;
  Thread reader=new Thread(()->{
   try(java.io.BufferedReader in=new java.io.BufferedReader(new java.io.InputStreamReader(child.getInputStream()))){
    for(String line;(line=in.readLine())!=null;)routed(line);
   }catch(Exception ended){/* The process ends with this scene. */}
   finally{child.destroyForcibly();}
  },"fold-panel-routing");
  reader.setDaemon(true);reader.start();
 }
 private synchronized void routed(String line)throws Exception{
  if(removing||closed||!routing.accept(line))return;
  routingSeen=true;
  if(!routing.bothDetached()||routedAt!=0&&SystemClock.elapsedRealtime()-routedAt<STALE_INFO_MS)return;
  /* DisplayInfo may already have exchanged them after the wait below expired. */
  if(routeWaitSince==0&&exchangedAt!=0&&SystemClock.elapsedRealtime()-exchangedAt<STALE_INFO_MS)return;
  routedAt=SystemClock.elapsedRealtime();
  submitMapping(stacks[1],stacks[0]);
  log.accept("PANEL_ROUTING both detached; pictures exchanged infoWaitMs="+(routeWaitSince==0?-1:routedAt-routeWaitSince));
  routeWaitSince=0;
 }
 private long exchangedAt;
 synchronized void refresh(LiveB8Power power)throws Exception{
  if(removing||closed)throw new IllegalStateException("Independent scene lease ended");lease=SystemClock.elapsedRealtime();
  Object a=power.info(0),b=power.info(1);if(a==null||b==null){observationValid=false;return;}
  String ai=LiveB8Power.physical(a),bi=LiveB8Power.physical(b);int sa=LiveB8Power.number(a,"layerStack"),sb=LiveB8Power.number(b,"layerStack");
  if(!SceneMapping.complete(ai,sa,bi,sb,ids[0],ids[1])){observationValid=false;return;}
  // Restore alpha.51's identity/stack exchange. Alpha.80's geometry wait can
  // retain the wrong root after physical routing has already changed. DisplayInfo
  // is still not atomic with compositor routing; see the two-order replay.
  observationValid=true;int next0=ids[0].equals(ai)?sa:sb,next1=ids[1].equals(ai)?sa:sb;
  if(next0==stacks[0]&&next1==stacks[1]){routeWaitSince=0;if(!mappingReady&&!mappingPending)submitMapping(next0,next1);return;}
  long now=SystemClock.elapsedRealtime();
  if(routedAt!=0&&now-routedAt<STALE_INFO_MS){observationValid=false;return;}
  if(routingSeen&&!routing.safe(next0,next1)){
   if(routeWaitSince==0)routeWaitSince=now;
   if(now-routeWaitSince<ROUTE_WAIT_MS){observationValid=false;return;}
  }
  log.accept("PANEL_ROUTING exchange from DisplayInfo waitedMs="+(routeWaitSince==0?0:now-routeWaitSince)+" routingSeen="+routingSeen);
  routeWaitSince=0;exchangedAt=now;
  submitMapping(next0,next1);
 }
 private void submitMapping(int a,int b)throws Exception{
  mappingReady=false;mappingPending=true;long serial=++mappingSerial;
  try(SurfaceControl.Transaction t=new SurfaceControl.Transaction()){
   // Native bar exposure is valid only for the old primary mapping.
   // Re-cover both complete scenes atomically with every layer-stack exchange.
   t.setCrop(roots[0],null).setCrop(roots[1],null);
   stack(t,roots[0],a);stack(t,roots[1],b);stacks[0]=a;stacks[1]=b;
   t.addTransactionCompletedListener(Runnable::run,stats->{synchronized(this){if(!removing&&serial==mappingSerial){mappingReady=true;mappingPending=false;}}}).apply();
  }
 }
 synchronized boolean mapped(){return !removing&&mappingReady&&observationValid;}
 synchronized void opacity(float value){
  if(removing||closed)return;
  try(SurfaceControl.Transaction t=new SurfaceControl.Transaction()){
   for(SurfaceControl root:roots)if(root!=null&&root.isValid())t.setAlpha(root,Math.max(0f,Math.min(1f,value)));
   t.apply();
  }
 }
 synchronized Object handles(){
  if(removing||closed)return null;
  Bundle all=new Bundle();
  for(int n=0;n<2;n++){
   Bundle row=new Bundle();row.putString("physical",ids[n]);row.putInt("width",widths[n]);row.putInt("height",heights[n]);row.putInt("rotation",rotations[n]);
   // Independent parcel reference survives controller cleanup while reply is written.
   Parcel p=Parcel.obtain();try{p.writeTypedObject(roots[n],0);p.setDataPosition(0);row.putParcelable("root",p.readTypedObject(SurfaceControl.CREATOR));}finally{p.recycle();}
   all.putBundle("p"+n,row);
  }
  return all;
 }
 synchronized boolean closed(){return closed;}
 synchronized void close(){
  if(removing)return;removing=true;mappingReady=false;mappingSerial++;
  if(routingLog!=null)routingLog.destroyForcibly();
  try(SurfaceControl.Transaction t=new SurfaceControl.Transaction()){
   for(SurfaceControl s:roots)if(s!=null&&s.isValid()){stack(t,s,-1);t.setVisibility(s,false).reparent(s,null);}
   // A color guard must never become a visible parentless layer during teardown.
   for(SurfaceControl s:guards)if(s!=null&&s.isValid()){stack(t,s,-1);t.setVisibility(s,false).reparent(s,null);}
   watchdog.schedule(()->{if(!closed)android.os.Process.killProcess(android.os.Process.myPid());},2,TimeUnit.SECONDS);
   t.addTransactionCompletedListener(Runnable::run,stats->{synchronized(this){
    for(SurfaceControl s:guards)if(s!=null)s.release();for(SurfaceControl s:roots)if(s!=null)s.release();closed=true;watchdog.shutdown();
   }}).apply();
  }catch(Exception e){android.os.Process.killProcess(android.os.Process.myPid());}
 }
}
