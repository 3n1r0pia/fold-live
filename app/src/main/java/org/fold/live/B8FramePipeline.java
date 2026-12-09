package org.fold.live;

import java.util.LinkedHashMap;

/** Main-thread pacing only. Latch permits the next draw; completion supplies
 * presentation evidence; neither event authorizes reuse of a GPU buffer. */
final class B8FramePipeline {
 private final LinkedHashMap<Long,Long> outstanding=new LinkedHashMap<>();
 private long serial,drawing,lastCompleted;
 private int peak;
 /** Frames that may be outstanding at once. 3 on the Fold 8: with 2 the cover screen (scanned out directly) stayed near 60 FPS. */
 static final int DEFAULT_LIMIT=3;
 private final int limit;
 B8FramePipeline(){this(DEFAULT_LIMIT);}
 B8FramePipeline(int limit){this.limit=limit;}
 boolean canBegin(){return drawing==0&&outstanding.size()<limit;}
 long begin(long now){
  if(!canBegin())throw new IllegalStateException("Frame pipeline full");
  drawing=++serial;outstanding.put(drawing,now);peak=Math.max(peak,outstanding.size());return drawing;
 }
 void latched(long ticket){if(drawing==ticket)drawing=0;}
 /** The frame's buffer transaction is being applied: the next frame may be recorded (still max 2 outstanding). */
 void submitted(long ticket){if(drawing==ticket)drawing=0;}
 boolean complete(long ticket){
  if(outstanding.remove(ticket)==null)return false;
  latched(ticket);
  if(ticket<=lastCompleted)return false;
  lastCompleted=ticket;return true;
 }
 void discard(long ticket){outstanding.remove(ticket);latched(ticket);}
 boolean contains(long ticket){return outstanding.containsKey(ticket);}
 boolean pending(){return !outstanding.isEmpty();}
 long oldestAge(long now){return outstanding.isEmpty()?0:Math.max(0,now-outstanding.values().iterator().next());}
 String report(){return "inFlight="+outstanding.size()+" peakInFlight="+peak+" limit="+limit+"; submit-paced, release-fence buffer reuse";}
}
