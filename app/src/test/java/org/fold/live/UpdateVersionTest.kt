package org.fold.live

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateVersionTest {
 @Test fun readsTheNumberFromReleaseNames(){
  assertEquals(listOf(1,1,1),UpdateVersion.parts("v1.1.1"))
  assertEquals(listOf(1,2),UpdateVersion.parts("1.2 Folio edition"))
  assertEquals(listOf(1,1),UpdateVersion.parts("v1.1-stable"))
  assertTrue(UpdateVersion.parts("nightly").isEmpty())
 }

 @Test fun onlyAHigherVersionIsNewer(){
  assertTrue(UpdateVersion.isNewer("v1.2","1.1.1 Folio edition"))
  assertTrue(UpdateVersion.isNewer("v1.1.1","1.1 Folio edition"))
  assertTrue(UpdateVersion.isNewer("v1.10","1.9"))
  assertFalse(UpdateVersion.isNewer("v1.1","1.1 Folio edition"))
  assertFalse(UpdateVersion.isNewer("v1.1-stable","1.1.1 Folio edition"))
  assertFalse(UpdateVersion.isNewer("v1.0","1.1"))
  assertFalse(UpdateVersion.isNewer("nightly","1.1"))
 }
}
