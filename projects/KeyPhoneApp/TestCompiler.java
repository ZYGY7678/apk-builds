import javax.tools.*;
public class TestCompiler {
    public static void main(String[] args) {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) {
            System.out.println("NO_COMPILER_AVAILABLE");
        } else {
            System.out.println("COMPILER_FOUND: " + compiler.getClass().getName());
        }
    }
}