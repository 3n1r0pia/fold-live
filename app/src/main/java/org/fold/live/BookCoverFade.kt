package org.fold.live

/**
 * Book animation: the cover dissolves to black as soon as the phone starts opening and stays black for the whole movement.
 * It lights up again only when the phone is completely closed: the controller then dissolves the whole scene (LiveB8Controller.revealCover).
 */
internal class BookCoverFade {
 private var started=false
 private var level=0f
 private var goal=0f
 private var at=0L
 /** 0 = picture, 1 = black. [outgoing]: the cover was the screen in use when the movement started; [show]: the cover becomes usable half way (hinge pause). */
 fun opacity(outgoing:Boolean,show:Boolean,now:Long):Float {
  if(!started){started=true;level=if(outgoing)0f else 1f;at=now}
  goal=if(show)0f else 1f
  val step=(now-at).coerceAtLeast(0L)/DURATION_MS
  at=now
  level=if(level<goal)minOf(goal,level+step) else maxOf(goal,level-step)
  return level*level*(3f-2f*level)
 }
 fun animating()=started&&level!=goal
 companion object{const val DURATION_MS=180f}
}
