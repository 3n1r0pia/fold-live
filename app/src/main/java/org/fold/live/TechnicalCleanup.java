package org.fold.live;

import java.io.File;

/**
 * Removes leftovers in the phone's technical folder (old copies of the app, empty helper
 * folders) at a calm moment: the hinge has been at an endpoint, with no animation running,
 * for a full minute. It never runs while a fold is starting or playing, and it runs on its
 * own low-priority thread so the angle reading is never delayed.
 */
final class TechnicalCleanup {
 private static final long QUIET_MS=60_000L;
 private static final long REPEAT_MS=6L*60*60*1000;
 private long quietSince=-1;
 private long lastRun=0;
 private boolean running;

 /** Call with every angle reply. `calm` is true at an endpoint with no animation in progress. */
 void tick(long now,boolean calm){
  if(!calm){quietSince=-1;return;}
  if(quietSince<0)quietSince=now;
  if(running||now-quietSince<QUIET_MS)return;
  if(lastRun!=0&&now-lastRun<REPEAT_MS)return;
  lastRun=now;
  running=true;
  Thread worker=new Thread(()->{
   try{run();}catch(Throwable ignored){/* Best effort: leftovers are removed next time. */}
   finally{synchronized(TechnicalCleanup.this){running=false;}}
  },"fold-cleanup");
  worker.setDaemon(true);
  worker.setPriority(Thread.MIN_PRIORITY);
  worker.start();
 }

 static void run(){
  File folder=new File("/data/local/tmp");
  long now=System.currentTimeMillis();
  org.fold.live.experimental.b8.LiveB8Controller.pruneLeftovers(folder,now);
  RotationRecoveryProcess.pruneStaleCopies(folder,now);
 }
}
