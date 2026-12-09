package org.fold.live;

import org.junit.Test;
import static org.junit.Assert.*;

public class HingeJitterSettingsTest {
 @Test public void encodingRoundTripsBothEnds(){
  for(float d:new float[]{0f,.5f,1f,2f,3.5f,4f}){
   int code=HingeJitterSettings.encode(d);
   assertNotEquals(1,code);
   assertEquals(d,HingeJitterSettings.closedMargin(code),.05f);
   assertEquals(d,HingeJitterSettings.openMargin(code),.05f);
  }
 }
 @Test public void valuesAreClampedToZeroToFourDegrees(){
  assertEquals(4f,HingeJitterSettings.sanitize(9f),0f);
  assertEquals(0f,HingeJitterSettings.sanitize(-2f),0f);
  assertEquals(HingeJitterSettings.DEFAULT,HingeJitterSettings.sanitize(Float.NaN),0f);
 }
 @Test public void legacyOnMarkerKeepsOldMargins(){
  assertEquals(2f,HingeJitterSettings.closedMargin(1),0f);
  assertEquals(3f,HingeJitterSettings.openMargin(1),0f);
  assertEquals(0f,HingeJitterSettings.closedMargin(0),0f);
 }
 @Test public void gatesUseTheSameToleranceAtBothEnds(){
  assertEquals(6f,ClosedHingeGate.startAngle(2f,4f),0f);
  assertEquals(168f,OpenHingeGate.startAngle(172f,4f),0f);
  ClosedHingeGate closed=new ClosedHingeGate();
  assertEquals(0f,closed.filter(3f,2f,2f,true),0f);   // within tolerance: still closed
  assertEquals(4.5f,closed.filter(4.5f,2f,2f,true),0f); // past 2+2: opening accepted
  ClosedHingeGate off=new ClosedHingeGate();
  assertTrue(off.filter(3f,2f,0f,true)>0f);             // 0 degrees: no latch
 }
}
