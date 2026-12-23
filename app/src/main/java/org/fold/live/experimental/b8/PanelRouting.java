package org.fold.live.experimental.b8;

import java.util.*;
import java.util.regex.*;

/**
 * Which content (layer stack) each physical panel really shows, read from the two lines Android logs for every panel
 * swap: the new value is prepared ("Layerstack set to") and then sent to the compositor ("eLayerStackChanged").
 * DisplayInfo announces the exchange up to 42 ms earlier (recorded on 2026-12-23): exchanging our pictures at that point
 * put the inner picture on the cover, and it stayed there until Android attached the panel again, up to 200 ms later.
 */
final class PanelRouting {
 static final int DETACHED=-1;
 private static final Pattern RECORD=Pattern.compile("^\\s*([0-9]+\\.[0-9]+)\\s");
 private static final Pattern PREPARED=Pattern.compile("Layerstack set to (-?\\d+) for (\\S+)");
 private static final Pattern SENT=Pattern.compile("eLayerStackChanged\\(index:\\d+\\) layerStack\\((-?\\d+)\\)");
 private static final class Change {final int panel,stack;Change(int panel,int stack){this.panel=panel;this.stack=stack;}}
 private final String first,second;
 private final int[] sent;
 private final long since;
 private final ArrayDeque<Change> prepared=new ArrayDeque<>();
 PanelRouting(String first,int firstStack,String second,int secondStack,long since){this.first=first;this.second=second;sent=new int[]{firstStack,secondStack};this.since=since;}
 /** True when the line changed what a panel shows. Records older than this object describe another swap. */
 boolean accept(String line){
  Matcher time=RECORD.matcher(line);
  if(!time.find()||(long)(Double.parseDouble(time.group(1))*1000)<since)return false;
  Matcher m=PREPARED.matcher(line);
  if(m.find()){
   int panel=m.group(2).equals(first)?0:m.group(2).equals(second)?1:-1;
   /* Only the newest value of a panel can still be sent: one that never was must not answer for a later one. */
   if(panel>=0){prepared.removeIf(c->c.panel==panel);prepared.add(new Change(panel,Integer.parseInt(m.group(1))));}
   return false;
  }
  m=SENT.matcher(line);
  if(!m.find())return false;
  int stack=Integer.parseInt(m.group(1));
  for(Iterator<Change> i=prepared.iterator();i.hasNext();){Change c=i.next();if(c.stack==stack){i.remove();sent[c.panel]=stack;return true;}}
  return false;
 }
 /** Android detaches both panels only to exchange them. */
 boolean bothDetached(){return sent[0]==DETACHED&&sent[1]==DETACHED;}
 /** True when no panel would show the picture of the other one with this assignment. */
 boolean safe(int firstStack,int secondStack){return (sent[0]==DETACHED||sent[0]==firstStack)&&(sent[1]==DETACHED||sent[1]==secondStack);}
}