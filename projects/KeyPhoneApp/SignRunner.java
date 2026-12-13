import java.util.spi.ToolProvider;
import java.util.Optional;

public class SignRunner {
    public static void main(String[] args) {
        Optional<ToolProvider> jarsigner = ToolProvider.findFirst("jarsigner");
        if (jarsigner.isPresent()) {
            int rc = jarsigner.get().run(System.out, System.err, args);
            System.out.println("JARSIGNER_EXIT=" + rc);
        } else {
            System.out.println("JARSIGNER_NOT_FOUND");
        }
    }
}