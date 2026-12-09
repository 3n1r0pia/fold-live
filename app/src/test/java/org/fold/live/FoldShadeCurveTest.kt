package org.fold.live
import org.junit.Assert.*
import org.junit.Test
class FoldShadeCurveTest {
 @Test fun coverFadeFinishesAt110(){assertTrue(FoldShadeCurve.progress(90f,false)<1f);assertEquals(1f,FoldShadeCurve.progress(110f,false),.00001f)}
 @Test fun endpointVisibility(){assertEquals(0f,FoldShadeCurve.alpha(FoldShadeCurve.progress(0f,false),1f),.00001f);assertEquals(0f,FoldShadeCurve.alpha(FoldShadeCurve.progress(180f,true),1f),.00001f)}
 @Test fun referenceNumericalSamples(){assertEquals(.392292f,FoldShadeCurve.alpha(.5f,.6f),.0001f);assertEquals(1f,FoldShadeCurve.alpha(1f,1f),.00001f);assertEquals(0f,FoldShadeCurve.alpha(1f,.2f),.00001f)}
 @Test fun gradientKeepsFixedInnerHalfClear(){for(x in listOf(.5f,.7f,1f))assertEquals(0f,FoldShadeCurve.alpha(1f,1f-2f*x),.00001f)}
 @Test fun standardPresentationUsesSameCurveAndImmediateInnerEndpoint(){
  for(inner in listOf(false,true))for(angle in listOf(0f,30f,80f,100f,150f))
   assertEquals(FoldShadeCurve.progress(angle,inner,172f),FoldShadeCurve.presentationProgress(angle,angle,inner,172f),0f)
  assertEquals(0f,FoldShadeCurve.presentationProgress(160f,172f,true,172f),0f)
  assertEquals(FoldShadeCurve.progress(160f,true,175f),FoldShadeCurve.presentationProgress(160f,172f,true,175f),0f)
 }
}
