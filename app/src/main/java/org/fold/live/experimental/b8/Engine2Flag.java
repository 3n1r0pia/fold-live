package org.fold.live.experimental.b8;

/** Fold 8 animation switch visible to the Java B8 controller (it runs in the Shizuku helper process). */
public final class Engine2Flag {
 /** Closing Home: keep the last frame until the inner panel is OFF (max 250 ms) instead of exposing black.
  * On by default; the app also sends it through the angle parcel. */
 public static volatile boolean closeHold=true;
 /** "Book opening" is on: the closing swap waits for the pages (LiveB8Policy.waitForPages). Sent through the angle parcel. */
 public static volatile boolean book=false;
 private Engine2Flag(){}
}
