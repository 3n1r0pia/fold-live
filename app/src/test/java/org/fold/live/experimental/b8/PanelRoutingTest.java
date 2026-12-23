package org.fold.live.experimental.b8;

import static org.junit.Assert.*;
import org.junit.Test;

public class PanelRoutingTest {
 private static final String COVER="local:4630947123231501204",INNER="local:4630947004648141459";
 private static String set(int stack,String panel){return "  100.500  2815  3421 I DisplayDevice: [0] Layerstack set to "+stack+" for "+panel;}
 private static String sent(int index,int stack){return "  100.500  4589  4728 I SurfaceComposerClient: apply DisplayState::eLayerStackChanged(index:"+index+") layerStack("+stack+")";}
 private static PanelRouting closed(){return new PanelRouting(COVER,0,INNER,1,100_000);}

 /** The opening recorded on 2026-12-23 where the inner picture appeared on the cover. */
 @Test public void picturesAreExchangedOnlyAfterBothPanelsAreDetached(){
  PanelRouting r=closed();
  assertFalse(r.safe(1,0));
  assertFalse(r.accept(set(-1,INNER)));assertTrue(r.accept(sent(0,-1)));
  assertFalse(r.bothDetached());assertFalse("the cover still shows its old stack",r.safe(1,0));
  assertFalse(r.accept(set(-1,COVER)));assertFalse("prepared, not sent yet",r.bothDetached());
  assertTrue(r.accept(sent(0,-1)));
  assertTrue(r.bothDetached());assertTrue(r.safe(1,0));
  r.accept(set(0,INNER));r.accept(set(1,COVER));r.accept(sent(0,1));r.accept(sent(1,0));
  assertFalse(r.bothDetached());assertTrue(r.safe(1,0));assertFalse(r.safe(0,1));
 }
 @Test public void oneTransactionCanDetachBoth(){
  PanelRouting r=closed();
  r.accept(set(-1,INNER));r.accept(set(-1,COVER));
  assertTrue(r.accept(sent(0,-1)));assertTrue(r.accept(sent(1,-1)));assertTrue(r.bothDetached());
 }
 @Test public void switchingOffOnePanelIsNotAnExchange(){
  PanelRouting r=closed();r.accept(set(-1,INNER));r.accept(sent(0,-1));assertFalse(r.bothDetached());
 }
 @Test public void aValueThatWasNeverSentDoesNotAnswerForALaterOne(){
  PanelRouting r=closed();
  r.accept(set(-1,INNER));r.accept(set(1,INNER));r.accept(sent(0,1));
  r.accept(set(-1,COVER));assertTrue(r.accept(sent(0,-1)));
  assertFalse("only the cover is detached",r.bothDetached());
 }
 @Test public void oldRecordsAndOtherDisplaysAreIgnored(){
  PanelRouting r=new PanelRouting(COVER,0,INNER,1,100_501);
  r.accept(set(-1,INNER));r.accept(set(-1,COVER));assertFalse(r.accept(sent(0,-1)));assertFalse(r.accept(sent(1,-1)));
  r=closed();r.accept(set(-1,"virtual:1"));assertFalse(r.accept(sent(0,-1)));
  assertFalse(r.accept("--------- beginning of main"));
 }
}