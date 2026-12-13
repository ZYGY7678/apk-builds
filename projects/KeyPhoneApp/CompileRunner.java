import javax.tools.*;
import java.util.*;
import java.io.*;

public class CompileRunner {
    public static void main(String[] args) throws Exception {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) {
            System.out.println("NO_COMPILER");
            System.exit(1);
        }
        List<String> options = Arrays.asList(
            "-classpath", "/home/claude/tools/1782120442752-android.jar",
            "-d", "/home/claude/build/obj",
            "-source", "8", "-target", "8"
        );
        List<String> sources = new ArrayList<>();
        sources.add("/home/claude/build/gen/com/keyphone/app/R.java");
        sources.add("/home/claude/build/src/com/keyphone/app/MainActivity.java");

        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        StandardJavaFileManager fm = compiler.getStandardFileManager(diagnostics, null, null);
        Iterable<? extends JavaFileObject> units = fm.getJavaFileObjectsFromStrings(sources);

        List<String> fullArgs = new ArrayList<>(options);
        JavaCompiler.CompilationTask task = compiler.getTask(
            new PrintWriter(System.out), fm, diagnostics, options, null, units);

        boolean success = task.call();
        for (Diagnostic<? extends JavaFileObject> d : diagnostics.getDiagnostics()) {
            System.out.println(d.toString());
        }
        fm.close();
        System.out.println(success ? "COMPILE_SUCCESS" : "COMPILE_FAILED");
    }
}