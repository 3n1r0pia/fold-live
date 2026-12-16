package org.fold.live;
/** Completion-paced: never queue overlapping Binder polls or catch-up bursts. */
final class PollCadence {
 static final class Endpoint {
  private float parkedAngle=Float.NaN;
  private long stillSince;
  int period(long now,float angle,float open,boolean fresh,boolean active){
   int next=angle<=2?0:angle>=open?1:-1;
   // A live session whose hinge has not moved at all for 250 ms, away from the ends, may read more slowly.
   // Any change of angle, an endpoint, or a missing reading goes back to the fast rate at once.
   if(active&&fresh&&Float.isFinite(angle)&&next<0){
    if(Float.compare(parkedAngle,angle)!=0){parkedAngle=angle;stillSince=now;}
    else if(now-stillSince>=250)return 32;
    return 4;
   }
   parkedAngle=Float.NaN;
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
