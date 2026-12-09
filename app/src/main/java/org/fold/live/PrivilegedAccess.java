package org.fold.live;

import android.content.*;
import rikka.shizuku.Shizuku;

/** Shizuku transport for the privileged helpers. */
public final class PrivilegedAccess {
 public static boolean pingBinder(){return Shizuku.pingBinder();}
 public static int checkSelfPermission(){return Shizuku.checkSelfPermission();}
 public static int getUid(){return Shizuku.getUid();}

 public static final class UserServiceArgs {
  final Shizuku.UserServiceArgs shizuku;
  public UserServiceArgs(ComponentName component){shizuku=new Shizuku.UserServiceArgs(component);}
  public UserServiceArgs daemon(boolean value){shizuku.daemon(value);return this;}
  public UserServiceArgs processNameSuffix(String value){shizuku.processNameSuffix(value);return this;}
  public UserServiceArgs version(int value){shizuku.version(value);return this;}
 }
 public static void bindUserService(UserServiceArgs args,ServiceConnection callback){Shizuku.bindUserService(args.shizuku,callback);}
 public static void unbindUserService(UserServiceArgs args,ServiceConnection callback,boolean remove){Shizuku.unbindUserService(args.shizuku,callback,remove);}
 private PrivilegedAccess(){}
}
