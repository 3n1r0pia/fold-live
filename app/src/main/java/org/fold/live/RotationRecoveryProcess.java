package org.fold.live;

import android.os.Looper;
import android.os.SystemClock;
import java.io.*;
import java.nio.file.Files;
import java.util.concurrent.*;

/** Shell-owned safety net: EOF survives removal of the app and death of its reader. */
public final class RotationRecoveryProcess implements AutoCloseable {
 private final Process process;
 private RotationRecoveryProcess(Process process){this.process=process;}
 static RotationRecoveryProcess start(String apk,int user)throws Exception {
  if(apk==null||!apk.startsWith("/data/app/")||!apk.endsWith("/base.apk"))
   throw new IOException("Recovery APK path unavailable; rotation hold not applied");
  try{pruneStaleCopies(new File("/data/local/tmp"),System.currentTimeMillis());}catch(RuntimeException ignored){/* Cleanup is best effort. */}
  File copy=File.createTempFile("fold-rotation-recovery-",".apk",new File("/data/local/tmp"));
  Process child=null;
  ExecutorService reader=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"rotation-recovery-ready");t.setDaemon(true);return t;});
  try {
   // An installed APK disappears during uninstall. Keep a private, read-only copy
   // until the recovery process has finished; no app data or signing keys are copied.
   android.system.Os.chmod(copy.getPath(),0600);
   Files.copy(new File(apk).toPath(),copy.toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);
   android.system.Os.chmod(copy.getPath(),0400);
   ProcessBuilder builder=new ProcessBuilder("/system/bin/app_process","/system/bin",
    "--nice-name=fold_rotation_recovery",RotationRecoveryProcess.class.getName(),Integer.toString(user),copy.getPath());
   builder.environment().put("CLASSPATH",copy.getPath());
   builder.redirectError(new File("/dev/null"));
   child=builder.start();
   final Process running=child;
   String ready=reader.submit(()->new BufferedReader(new InputStreamReader(running.getInputStream())).readLine()).get(10,TimeUnit.SECONDS);
   if(!"READY".equals(ready)||!child.isAlive())throw new IOException("Rotation recovery helper did not become ready");
   return new RotationRecoveryProcess(child);
  }catch(Exception error){if(child!=null)child.destroyForcibly();copy.delete();throw error;}
  finally{reader.shutdownNow();}
 }
 /** A helper that is killed never deletes its APK copy. Remove the copies no running helper uses.
  * Copies from the last minute are kept (a helper may be starting). If a running helper cannot
  * be inspected, nothing is removed. */
 static void pruneStaleCopies(File dir,long now){
  File[] copies=dir.listFiles(f->f.isFile()&&f.getName().startsWith("fold-rotation-recovery-")&&f.getName().endsWith(".apk")&&now-f.lastModified()>60_000L);
  if(copies==null||copies.length==0)return;
  File[] processes=new File("/proc").listFiles(f->f.getName().matches("[0-9]+"));
  if(processes==null)return;
  StringBuilder used=new StringBuilder();
  for(File process:processes){
   String command;
   try{command=new String(Files.readAllBytes(new File(process,"cmdline").toPath()),java.nio.charset.StandardCharsets.UTF_8);}catch(IOException|RuntimeException gone){continue;}
   if(!command.contains("fold_rotation_recovery")&&!command.contains("RotationRecoveryProcess"))continue;
   try{
    used.append(command.replace('\0',' ')).append('\n');
    used.append(new String(Files.readAllBytes(new File(process,"environ").toPath()),java.nio.charset.StandardCharsets.UTF_8).replace('\0','\n')).append('\n');
   }catch(IOException|RuntimeException cannotInspect){return;}
  }
  String inUse=used.toString();
  for(File copy:copies)if(!inUse.contains(copy.getPath()))copy.delete();
 }
 boolean alive(){return process.isAlive();}
 public void close(){try{process.getOutputStream().close();}catch(IOException ignored){}}
 static void awaitOwnerExit(InputStream input)throws IOException{while(input.read()!=-1){}}
 public static void main(String[] args)throws Exception {
  if(args.length!=2)throw new IllegalArgumentException("Expected user and recovery APK");
  int user=Integer.parseInt(args[0]);
  File copy=new File(args[1]);
  if(user<0||!copy.getCanonicalPath().startsWith("/data/local/tmp/fold-rotation-recovery-"))throw new IllegalArgumentException("Invalid recovery arguments");
  try {
   Looper.prepareMainLooper();
   // Resolve the restoration APIs before permitting the owner to change settings.
   FoldRotationHold.checkRecoveryBackend(user);
   System.out.println("READY");System.out.flush();
   awaitOwnerExit(System.in); // Pipe closure is independent of uninstall broadcasts.
   // Never steal a live owner's lease. Retry transient display remapping / system
   // service failures, then retain the journal for the existing next-start recovery.
   for(int attempt=0;attempt<300;attempt++){
    try{if(FoldRotationHold.recoverAfterOwnerExit(user))return;}catch(Exception ignored){}
    SystemClock.sleep(2000);
   }
  }finally{copy.delete();}
 }
}
