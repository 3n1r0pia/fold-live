package org.fold.live

/** Compares release names such as "v1.1.1", "1.1.1 Folio edition" or "v1.1-stable". */
internal object UpdateVersion {
 private val number=Regex("""\d+(?:\.\d+)*""")

 /** The first run of dotted numbers in the text, or an empty list when there is none. */
 fun parts(text:String):List<Int>{
  val found=number.find(text)?:return emptyList()
  return found.value.split('.').map{it.toIntOrNull()?:0}
 }

 /** True only when both names hold a version number and the candidate is higher. */
 fun isNewer(candidate:String,current:String):Boolean{
  val a=parts(candidate)
  val b=parts(current)
  if(a.isEmpty()||b.isEmpty())return false
  for(index in 0 until maxOf(a.size,b.size)){
   val x=a.getOrElse(index){0}
   val y=b.getOrElse(index){0}
   if(x!=y)return x>y
  }
  return false
 }
}
