package android.content;
import java.util.HashMap;
public class SharedPreferences { HashMap<String,Object> s; public SharedPreferences(HashMap<String,Object> s){this.s=s;}
 public int getInt(String k,int d){Object o=s.get(k);return o==null?d:(Integer)o;}
 public boolean getBoolean(String k,boolean d){Object o=s.get(k);return o==null?d:(Boolean)o;}
 public String getString(String k,String d){Object o=s.get(k);return o==null?d:(String)o;}
 public Editor edit(){return new Editor();}
 public class Editor { public Editor putInt(String k,int v){s.put(k,v);return this;}
  public Editor putBoolean(String k,boolean v){s.put(k,v);return this;}
  public Editor putString(String k,String v){s.put(k,v);return this;}
  public boolean commit(){return true;} } }