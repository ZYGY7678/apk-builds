import java.util.jar.*;
import java.util.zip.ZipEntry;
import java.util.Enumeration;

public class VerifyRunner {
    public static void main(String[] args) throws Exception {
        JarFile jf = new JarFile(args[0], true);
        Enumeration<JarEntry> entries = jf.entries();
        int verified = 0, total = 0;
        while (entries.hasMoreElements()) {
            JarEntry je = entries.nextElement();
            if (je.isDirectory()) continue;
            total++;
            try (java.io.InputStream is = jf.getInputStream(je)) {
                byte[] buf = new byte[8192];
                while (is.read(buf) != -1) {}
            }
            if (je.getCodeSigners() != null) verified++;
        }
        System.out.println("total_entries=" + total + " signed_entries=" + verified);
        jf.close();
    }
}