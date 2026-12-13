package javax.microedition.io.file;
import java.io.*;
public interface FileConnection extends javax.microedition.io.Connection {
  boolean exists(); boolean isDirectory(); long fileSize();
  InputStream openInputStream() throws IOException;
  java.util.Enumeration list() throws IOException;
  void close() throws IOException;
}