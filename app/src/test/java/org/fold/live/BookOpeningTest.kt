package org.fold.live

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BookOpeningTest {
 @Test fun movesFromTheFirstDegreesToFlat(){
  assertEquals(1f,BookOpening.progress(0f,0f,172f),0f)
  assertTrue(BookOpening.progress(10f,10f,172f)<BookOpening.progress(3f,3f,172f))
  assertEquals(.5f,BookOpening.progress(86f,86f,172f),.001f)
  assertEquals(0f,BookOpening.progress(150f,172f,172f),0f)
  assertEquals(0f,BookOpening.progress(Float.NaN,20f,172f),0f)
 }
 @Test fun coverDissolvesWhileOpeningAndStaysBlack(){
  val fade=BookCoverFade()
  assertEquals(0f,fade.opacity(true,false,1000),0f)
  assertTrue(fade.animating())
  assertEquals(.5f,fade.opacity(true,false,1090),.01f)
  assertEquals(1f,fade.opacity(true,false,1200),0f)
  assertTrue(!fade.animating())
 }
 @Test fun coverIsBlackWhileClosingUnlessItIsNeededHalfWay(){
  val fade=BookCoverFade()
  assertEquals(1f,fade.opacity(false,false,1000),0f)
  assertEquals(1f,fade.opacity(false,false,1900),0f)
  assertEquals("hinge pause",0f,fade.opacity(false,true,2200),0f)
 }
 @Test fun closingStartsFlatInsteadOfJumping(){
  assertEquals(172f,BookOpening.firstPose(true,true,true,120f,172f),0f)
  assertEquals("opening",20f,BookOpening.firstPose(true,true,false,20f,172f),0f)
  assertEquals("standard animation",120f,BookOpening.firstPose(false,true,true,120f,172f),0f)
 }
 /** Reading the picture at 1-u with the mirrored offset must land on the same point as the unmirrored placement. */
 @Test fun mirroredHalfReadsTheSamePlacement(){
  val scale=1.9f;val offset=-.9f;val screen=.8f
  val direct=screen*scale+offset
  val mirrored=1f-((1f-screen)*scale+BookOpening.mirroredOffset(scale,offset))
  assertEquals(direct,mirrored,.0001f)
 }
}