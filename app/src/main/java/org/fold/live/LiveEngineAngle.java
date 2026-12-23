package org.fold.live;

/**
 * Samsung runs one wallpaper engine per panel and both answer every angle request, in any order. Only one follows the
 * hinge; the other stays frozen on an old value, and around the panel swap the frozen one can be the engine marked
 * "visible" (up to 38 degrees wrong for half a second, recorded on 2026-12-23). Replies carry no engine name, so this
 * class remembers the frozen value: a reply that is neither the followed nor the frozen value is the hinge moving.
 */
final class LiveEngineAngle {
 private static final int WARM_UP=4,SILENT=5,MEMORY=8;
 /** At rest the visible engine always catches up (547 ms at most in the recordings). */
 private static final long REST_MS=800;
 /** One engine can lag and let the frozen one answer several times in a row: that burst is not a silence. */
 private static final long SILENT_MS=150,PAUSE_MS=60;
 private int replies,liveAt,movedAt,seenFlags;
 /** Milliseconds during which the engines were answering: a pause of both counts at most PAUSE_MS. */
 private long clock,liveClock,movedClock,lastMs;
 /** Followed value, frozen value (NaN until seen again after a movement), and both as they were before that movement. */
 private float live,frozen,previousLive,previousFrozen,olderLive;
 private boolean undecided;
 private long hiddenSince;

 LiveEngineAngle(){reset();}
 void reset(){replies=liveAt=movedAt=seenFlags=0;clock=liveClock=movedClock=lastMs=0;live=frozen=previousLive=previousFrozen=olderLive=Float.NaN;undecided=false;hiddenSince=-1;}

 /** True when this reply is the hinge angle; false for the frozen engine. */
 boolean accept(float value,boolean visible,long atMs){
  /* The visible flag can change hands during a pause, so what it said before proves nothing. */
  if(atMs-lastMs>PAUSE_MS)seenFlags=0;
  clock+=Math.max(0,Math.min(atMs-lastMs,PAUSE_MS));lastMs=atMs;
  boolean hinge=follow(value,visible,atMs);
  if(hinge){liveClock=clock;seenFlags=0;}
  return hinge;
 }

 private boolean follow(float value,boolean visible,long atMs){
  replies++;
  /* Safety net: never stay on a hidden engine while the visible one steadily says something else. */
  if(value==live){if(visible)hiddenSince=-1;}
  else if(visible&&value==frozen){
   if(hiddenSince<0)hiddenSince=atMs;
   else if(atMs-hiddenSince>=REST_MS){frozen=live;live=value;liveAt=replies;hiddenSince=-1;return true;}
  }
  if(replies<=WARM_UP){
   /* Not enough history to see a movement: trust the visible flag. */
   if(visible||Float.isNaN(live)){if(Float.isNaN(frozen)&&!Float.isNaN(live)&&live!=value)frozen=live;live=value;}
   else if(value!=live)frozen=value;
   if(frozen==live)frozen=Float.NaN;
   if(value==live)liveAt=replies;
   return value==live&&(visible||replies==WARM_UP);
  }
  if(value==live){
   /* The old value was seen once and the new one is still coming: the engines traded roles. */
   if(undecided){frozen=previousLive;undecided=false;}
   liveAt=replies;return true;
  }
  if(!Float.isNaN(frozen)){
   if(value!=frozen){move(value);return true;}
   /* The followed engine went silent, or reached the frozen value: then both the visible and the hidden one say it. */
   seenFlags|=visible?1:2;
   if(replies-liveAt>=SILENT&&(seenFlags==3||clock-liveClock>=SILENT_MS)){live=value;liveAt=replies;return true;}
   return false;
  }
  boolean remembered=replies-movedAt<=MEMORY||clock-movedClock<=SILENT_MS;
  if(remembered&&value==previousFrozen){
   if(undecided){/* Jitter: the hinge really went back to its previous value. */live=previousLive;liveAt=replies;undecided=false;}
   frozen=value;return value==live;
  }
  if(remembered&&value==previousLive){undecided=true;return false;}
  if(remembered&&value==olderLive){frozen=value;return false;}
  move(value);return true;
 }

 private void move(float value){
  movedClock=clock;
  if(undecided)frozen=previousLive;
  olderLive=Float.isNaN(frozen)?previousLive:Float.NaN;
  previousLive=live;if(!Float.isNaN(frozen))previousFrozen=frozen;
  live=value;frozen=Float.NaN;undecided=false;liveAt=movedAt=replies;hiddenSince=-1;
 }
}