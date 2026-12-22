package org.fold.live.wallpaperlayer;
import static org.junit.Assert.assertEquals;
import java.io.StringReader;
import java.util.Collections;
import org.junit.Test;
public class PhotoOrderTest {
 private static String window(String title,int display,String token){
  return "  Window #9 Window{af23c1b u0 "+title+"}:\n    mDisplayId="+display+" mSession=Session{x}\n    mBaseLayer=11000 mSubLayer=0    mToken="+token+"\n";
 }
 private static String photo(int display){return window(PhotoOrder.TITLE,display,"WindowToken{874fb91 type=2620}");}
 private static String home(int display){return window("com.samsung.FoldInteractive",display,"WallpaperWindowToken{62903b5 showWhenLocked=false}_<system|primary>");}
 private static String lock(int display){return window("ImageWallpaper",display,"WallpaperWindowToken{341f15a showWhenLocked=true}_<lock|primary>");}
 private static java.util.Set<Integer> covered(String dump)throws Exception{return PhotoOrder.covered(new StringReader(dump));}
 @Test public void homeWallpaperInFrontCoversPhoto()throws Exception{assertEquals(Collections.singleton(0),covered(home(0)+home(0)+photo(0)+lock(0)));}
 @Test public void photoInFrontIsFine()throws Exception{assertEquals(Collections.emptySet(),covered(photo(0)+home(0)+lock(0)));}
 @Test public void lockWallpaperIsIgnored()throws Exception{assertEquals(Collections.emptySet(),covered(lock(0)+photo(0)+home(0)));}
 @Test public void displaysAreSeparate()throws Exception{assertEquals(Collections.emptySet(),covered(home(0)+photo(1)));}
 @Test public void oldPhotoBehindDuringSwapIsIgnored()throws Exception{assertEquals(Collections.emptySet(),covered(photo(0)+home(0)+photo(0)));}
}
