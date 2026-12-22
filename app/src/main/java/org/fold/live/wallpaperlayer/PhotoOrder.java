package org.fold.live.wallpaperlayer;
import java.io.*;
import java.util.*;
import java.util.regex.*;
/**
 * The photo window and Android's wallpaper share one window layer, where the newest window is in front.
 * When Samsung recreates its Home wallpaper it lands above our photo and shows in Recents and transitions.
 * Reads 'dumpsys window windows' (listed front to back) and names the displays whose photo is covered.
 */
final class PhotoOrder {
 static final String TITLE="Fold persistent wallpaper photo";
 private static final Pattern DISPLAY=Pattern.compile("mDisplayId=(\\d+)");
 private PhotoOrder(){}
 static Set<Integer> covered(Reader input)throws IOException{
  BufferedReader reader=new BufferedReader(input);
  Set<Integer> wallpaper=new HashSet<>(),seen=new HashSet<>(),covered=new TreeSet<>();
  String line;boolean photo=false,system=false;int display=-1;
  while(true){
   line=reader.readLine();
   boolean header=line!=null&&line.trim().startsWith("Window #");
   if(line==null||header){
    if(display>=0){
     if(system)wallpaper.add(display);
     /* Only the front photo of a display matters: during a swap the old one is still behind it. */
     else if(photo&&seen.add(display)&&wallpaper.contains(display))covered.add(display);
    }
    if(line==null)return covered;
    photo=line.contains(TITLE);system=false;display=-1;continue;
   }
   /* The lock screen wallpaper is left alone: the photo belongs to the Home side only. */
   if(line.contains("mToken=WallpaperWindowToken")&&line.contains("<system"))system=true;
   if(display<0){Matcher m=DISPLAY.matcher(line);if(m.find())display=Integer.parseInt(m.group(1));}
  }
 }
}
