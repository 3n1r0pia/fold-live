package org.fold.live.experimental.b8;

import static org.junit.Assert.*;
import org.junit.Test;

public class BookClosingTest {
 @Test public void openingSwapWaitsForTheCoverToDissolve(){
  assertTrue(LiveB8Policy.waitForCover(true,2,1,12,50));
  assertFalse(LiveB8Policy.waitForCover(true,2,1,12,200));
  assertFalse("fast opening",LiveB8Policy.waitForCover(true,2,1,85,50));
  assertFalse("closing",LiveB8Policy.waitForCover(true,1,2,12,50));
  assertFalse(LiveB8Policy.waitForCover(false,2,1,12,50));
 }
 @Test public void closedCoverDissolvesToTheRealScreen(){
  assertEquals(1f,LiveB8Policy.coverBlack(0),0f);
  assertEquals(.5f,LiveB8Policy.coverBlack(LiveB8Policy.BOOK_REVEAL/2),.01f);
  assertEquals(0f,LiveB8Policy.coverBlack(LiveB8Policy.BOOK_REVEAL),0f);
 }
 @Test public void closingSwapWaitsForThePages(){
  assertTrue(LiveB8Policy.waitForPages(true,1,2,150,172));
  assertFalse(LiveB8Policy.waitForPages(true,1,2,75,172));
  assertFalse(LiveB8Policy.waitForPages(true,1,2,0,172));
  assertFalse("standard animation unchanged",LiveB8Policy.waitForPages(false,1,2,150,172));
  assertFalse("opening unchanged",LiveB8Policy.waitForPages(true,2,1,20,172));
  assertFalse("endpoint always follows Android",LiveB8Policy.waitForPages(true,1,2,175,172));
 }
}
