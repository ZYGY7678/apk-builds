package javax.microedition.io;
import java.io.*;
public class Connector {
  public static Connection open(String url, int mode) throws IOException {
    String p = url.startsWith("file://") ? url.substring(7) : url;
    p = java.net.URLDecoder.decode(p.replace("+","%2B"), "UTF-8");
    return new Impl(new File(p));
  }
  static class Impl implements javax.microedition.io.file.FileConnection {
    File f; Impl(File f){this.f=f;}
    public boolean exists(){return f.exists();}
    public boolean isDirectory(){return f.isDirectory();}
    public long fileSize(){return f.length();}
    public InputStream openInputStream() throws IOException { return new FileInputStream(f); }
    public java.util.Enumeration list() { java.util.Vector v=new java.util.Vector(); String[] l=f.list(); if(l!=null) for(String s:l) v.addElement(s); return v.elements(); }
    public void close(){}
  }
}