package org.fold.live
/** Custom-wallpaper pixel probe removed in the slim Fold Mode build; kept as a no-op for existing call sites. */
internal object WallpaperVisibilityProbe {
 fun report()=""
 fun skipped(session:Long,stage:String,reason:String){}
 fun sample(session:Long,stage:String,task:Int,physical:String,display:Int,underPresentation:Boolean=false,done:()->Unit={}){done()}
}
