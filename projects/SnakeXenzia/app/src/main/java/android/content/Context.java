package android.content;
public class Context { public static final int MODE_PRIVATE=0;
 public java.util.HashMap<String,Object> store=new java.util.HashMap<String,Object>();
 public SharedPreferences getSharedPreferences(String n,int m){ return new SharedPreferences(store);} }