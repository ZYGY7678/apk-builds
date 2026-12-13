package com.hardmute;

import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.InputStreamReader;

/** מריץ פקודות דרך su. לא לקרוא מה-UI thread. */
final class RootShell {

    static final class Result {
        final int code;
        final String out;
        Result(int code, String out) { this.code = code; this.out = out; }
    }

    private RootShell() {}

    static Result run(String... commands) {
        Process p = null;
        try {
            ProcessBuilder pb = new ProcessBuilder("su");
            pb.redirectErrorStream(true);
            p = pb.start();
            DataOutputStream os = new DataOutputStream(p.getOutputStream());
            for (String c : commands) {
                os.writeBytes(c + "\n");
            }
            os.writeBytes("exit\n");
            os.flush();

            BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
            }
            int code = p.waitFor();
            return new Result(code, sb.toString());
        } catch (Exception e) {
            return new Result(-1, "");
        } finally {
            if (p != null) p.destroy();
        }
    }

    static boolean hasRoot() {
        return run("id").out.contains("uid=0");
    }
}