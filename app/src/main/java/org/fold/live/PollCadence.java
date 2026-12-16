package org.fold.live;
/** Completion-paced: never queue overlapping Binder polls or catch-up bursts. */
final class PollCadence {
 static final class Endpoint {
  private float parkedAngle=Float.NaN;
  private long stillSince;
  /* The hinge angle is renewed about every 40 ms; after a new value is seen, the next poll can wait until just before the following one. */
  private float lastSeen=Float.NaN;
  private long lastChange;
  private boolean steady;
  int period(long now,float angle,float open,boolean fresh,boolean active){
   int next=angle<=2?0:angle>=open?1:-1;
   // A live session whose hinge has not moved at all for 250 ms, away from the ends, may read more slowly.
   // Any change of angle, an endpoint, or a missing reading goes back to the fast rate at once.
   if(active&&fresh&&Float.isFinite(angle)&&next<0){
    if(Float.compare(lastSeen,angle)!=0){
     if(!Float.isNaN(lastSeen)&&lastChange>0){long g=now-lastChange;steady=g>=32&&g<=48;}
     lastSeen=angle;lastChange=now;
    }
    if(Float.compare(parkedAngle,angle)!=0){parkedAngle=angle;stillSince=now;}
    else if(now-stillSince>=250)return 32;
    /* Steady 40 ms rhythm: sleep until 8 ms before the next expected value (never longer than 40 ms); a miss goes back to 4 ms at once. */
    if(steady){long wait=lastChange+40-8-now;if(wait>4)return (int)Math.min(wait,32);}
    return 4;
   }
   parkedAngle=Float.NaN;lastSeen=Float.NaN;lastChange=0;steady=false;
   if(active||!fresh||!Float.isFinite(angle)||next<0)return 4;
   // A screen-on endpoint is the start of the next fold. The former 100 ms
   // idle interval delayed discovering motion before any renderer could start.
   // Screen-off throttling is still applied independently by delay().
   return 32;
  }
 }
 static long delay(boolean interactive, long elapsedMs, boolean urgent) {
  if (urgent && interactive) return 0;
  return Math.max(1, (interactive ? 4 : 500) - Math.max(0, elapsedMs));
 }
}
