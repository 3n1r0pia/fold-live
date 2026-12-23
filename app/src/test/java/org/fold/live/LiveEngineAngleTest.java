package org.fold.live;

import static org.junit.Assert.*;
import org.junit.Test;

public class LiveEngineAngleTest {
 /** Feeds pairs of replies {value, visible(1/0), value, visible(1/0)}; returns the last angle published. */
 private static float run(LiveEngineAngle engine,float[][] pairs){
  float angle=Float.NaN;long time=1000;
  for(float[] p:pairs){time+=32;for(int n=0;n<4;n+=2)if(engine.accept(p[n],p[n+1]==1,time))angle=p[n];}
  return angle;
 }
 @Test public void frozenVisibleEngineIsIgnoredWhileTheOtherMoves(){
  assertEquals(41f,run(new LiveEngineAngle(),new float[][]{{70,1,70,0},{64,1,70,0},{57,1,70,0},{57,1,50,0},{41,0,57,1}}),0);
 }
 @Test public void startTrustsTheVisibleEngineInAnyOrder(){
  assertEquals(0f,run(new LiveEngineAngle(),new float[][]{{116,0,0,1},{0,1,116,0}}),0);
  assertEquals(0f,run(new LiveEngineAngle(),new float[][]{{0,1,116,0},{116,0,0,1}}),0);
 }
 @Test public void jitterBackToTheSameValueNeverPicksTheFrozenEngine(){
  assertEquals(0f,run(new LiveEngineAngle(),new float[][]{{0,1,46,0},{1,1,46,0},{0,1,46,0},{46,0,0,1},{1,1,46,0},{46,0,0,1}}),0);
 }
 @Test public void crossingTheFrozenValueKeepsFollowing(){
  assertEquals(61f,run(new LiveEngineAngle(),new float[][]{{57,1,50,0},{57,1,55,0},{57,1,57,0},{59,0,57,1},{57,1,61,0}}),0);
 }
 @Test public void crossingInBurstsWithSwappedOrderKeepsFollowing(){
  assertEquals(40f,run(new LiveEngineAngle(),new float[][]{{76,1,69,0},{69,0,76,1},{72,1,69,0},{69,1,69,0},{69,0,69,1},{69,1,69,0},{62,1,69,0},{69,0,62,1},{46,0,69,0},{69,0,46,0},{40,0,69,0}}),0);
 }
 @Test public void theOtherEngineWakingUpIsFollowed(){
  assertEquals(120f,run(new LiveEngineAngle(),new float[][]{{90,1,40,0},{95,1,40,0},{95,1,100,0},{110,0,95,1},{95,1,120,0},{95,1,120,0}}),0);
 }
 @Test public void rolesTradedDuringAMovementDoNotLockOnTheFrozenEngine(){
  assertEquals(1f,run(new LiveEngineAngle(),new float[][]{{46,0,87,0},{46,0,87,0},{27,0,87,0},{87,0,27,0},{27,0,4,1},{4,1,27,0},{27,0,1,1},{1,1,27,0},{27,0,1,1}}),0);
 }
 @Test public void atRestTheVisibleEngineWinsInTheEnd(){
  float[][] rest=new float[40][];rest[0]=new float[]{10,1,27,0};rest[1]=new float[]{10,1,27,0};
  for(int n=2;n<40;n++)rest[n]=new float[]{10,1,30,0};
  assertEquals(10f,run(new LiveEngineAngle(),rest),0);
 }
 @Test public void singleEngineIsAlwaysAccepted(){
  LiveEngineAngle engine=new LiveEngineAngle();
  for(int angle=0;angle<=180;angle+=7)assertTrue(engine.accept(angle,true,angle));
  for(int n=0;n<20;n++)assertTrue(engine.accept(175,false,200+n*32));
 }
 /** Recorded on 2026-12-23: the closing hinge seemed to go back from 150 to 160 degrees for 8 ms. */
 @Test public void aBurstOfTheFrozenEngineIsNotASilence(){
  LiveEngineAngle engine=new LiveEngineAngle();
  run(engine,new float[][]{{158,1,160,0},{158,1,160,0},{158,1,160,0},{154,1,160,0}});
  for(int n=0;n<6;n++)assertTrue(engine.accept(150,true,1172));
  for(int n=0;n<8;n++)assertFalse(engine.accept(160,false,1173));
  assertTrue(engine.accept(146,true,1181));
 }
 @Test public void theFrozenValueIsRememberedThroughABurstOfTheOther(){
  LiveEngineAngle engine=new LiveEngineAngle();
  run(engine,new float[][]{{20,1,52,0},{20,1,52,0},{19,1,52,0},{18,1,52,0}});
  for(int n=0;n<12;n++)assertTrue(engine.accept(15,true,1190));
  for(int n=0;n<12;n++)assertFalse(engine.accept(52,false,1190));
 }
 @Test public void aPauseOfBothEnginesIsNotASilence(){
  LiveEngineAngle engine=new LiveEngineAngle();
  run(engine,new float[][]{{134,1,128,0},{131,1,128,0},{131,1,128,0},{122,0,128,1}});
  for(int n=0;n<8;n++)assertFalse(engine.accept(128,true,1134));
  assertFalse(engine.accept(128,false,1309));assertTrue(engine.accept(113,false,1309));
 }
 @Test public void anEngineThatReallyStopsAnsweringIsReplaced(){
  LiveEngineAngle engine=new LiveEngineAngle();
  run(engine,new float[][]{{40,1,90,0},{40,1,90,0},{42,1,90,0}});
  boolean followed=false;for(int n=1;n<=8;n++)followed=engine.accept(90,false,1096+n*32);
  assertTrue(followed);
 }
 @Test public void aRestartInTheMiddleOfAFoldKeepsTheFrozenValue(){
  LiveEngineAngle engine=new LiveEngineAngle();
  engine.accept(85,true,1000);engine.accept(94,false,1000);engine.accept(94,false,1013);
  assertTrue(engine.accept(81,true,1013));
  for(int n=0;n<6;n++){assertFalse(engine.accept(94,false,1016+n*4));assertTrue(engine.accept(81,true,1016+n*4));}
 }
 @Test public void hiddenRepliesAreParsed(){
  String action="org.fold.live.wallpaperprobe.READ_5";
  String line="1.0 1 1 I SprWallpaper|FoldInteractive: onCommand: action="+action+", mCurrentAngle=41.0, isVisible=false";
  assertEquals(41f,AngleParser.parse(line,action),0);assertFalse(AngleParser.visible(line));
 }
}