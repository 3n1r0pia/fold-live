package org.fold.live.experimental.b8;

/** Pure live-hinge decisions. No lab countdown or simulated timeline. */
final class LiveB8Policy {
 static final long STALE_MS=2000, HEARTBEAT_MS=2500, TRANSITION_MS=6000;
 static boolean usable(boolean enabled,long now,long heartbeat,long sample,float angle){
  return enabled&&Float.isFinite(angle)&&sample>0&&now-sample<=STALE_MS&&now-heartbeat<=HEARTBEAT_MS;
 }
 // A 40-degree hold band prevents repeated primary remaps during mid-fold demos.
 static float opening(float handoff,float open){return Math.min(open,handoff+20f);}
 static float closing(float handoff){return Math.max(0f,handoff-20f);}
 static int target(float angle,int current,float handoff,float open){
  if(angle<=0)return 2;
  if(angle>=open)return 1;
  if(current==1)return angle<=closing(handoff)?2:1;
  return angle>=opening(handoff,open)?1:2;
 }
 // The first leg starts from the active physical panel. Once moving, use
 // travel back from the furthest point solely to distinguish reversal from jitter.
 static final class MotionLeg {
  private int target;
  private float extreme;
  void start(int destination,float angle) { target=destination; extreme=angle; }
  int observe(float angle) {
   if (target==1) {
    extreme=Math.max(extreme,angle);
    if (extreme-angle>=5f) start(2,angle);
   } else {
    extreme=Math.min(extreme,angle);
    if (angle-extreme>=5f) start(1,angle);
   }
   return target;
  }
 }
 /** Book animation: on closing, Android switches the panel light off for a moment at the swap. Wait until the pages are nearly shut. */
 static final float BOOK_CLOSING=75f;
 static boolean waitForPages(boolean book,int current,int wanted,float angle,float open){
  return book&&current==1&&wanted==2&&!endpoint(angle,open)&&angle>BOOK_CLOSING;
 }
 /** Book animation: on opening, the cover first dissolves to black; the swap would freeze it half way. A fast opening does not wait. */
 static final long BOOK_COVER_FADE=200;static final float BOOK_OPENING=80f;
 static boolean waitForCover(boolean book,int current,int wanted,float angle,long sinceReady){
  return book&&current==2&&wanted==1&&angle<BOOK_OPENING&&sinceReady>=0&&sinceReady<BOOK_COVER_FADE;
 }
 /** Book animation, phone completely closed: the black over the cover dissolves and uncovers the real screen. 1 = still black, 0 = done. */
 static final long BOOK_REVEAL=180;
 static float coverBlack(long sinceReveal){
  float t=Math.max(0f,Math.min(1f,sinceReveal/(float)BOOK_REVEAL));
  return 1f-t*t*(3f-2f*t);
 }
 static boolean endpoint(float angle,float open){return angle<=0||angle>=open;}
 static boolean nativePanelMatches(float angle,float open,String physical,String inner,String cover){
  return angle<=0?cover.equals(physical):angle>=open?inner.equals(physical):true;
 }
 static boolean stable(long now,long since){return since>=0&&now-since>=75;}
 static boolean reveal(long now,long verified){return verified>=0&&now-verified>=150;}
}
