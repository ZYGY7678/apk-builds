import com.chordengine.*;
import java.nio.*; import java.nio.file.*;
public class DecoderTest {
    public static void main(String[] a) throws Exception {
        for (String name : new String[]{"2e1d", "btc"}) {
            ByteBuffer lb = ByteBuffer.wrap(Files.readAllBytes(Paths.get("desktop_test/logits_" + name + ".f32"))).order(ByteOrder.LITTLE_ENDIAN);
            ByteBuffer eb = ByteBuffer.wrap(Files.readAllBytes(Paths.get("desktop_test/labels_" + name + ".i32"))).order(ByteOrder.LITTLE_ENDIAN);
            int frames = eb.remaining() / 4, nWin = (frames + 107) / 108;
            float[][][] L = new float[nWin][108][170];
            for (int w = 0; w < nWin; w++) for (int t = 0; t < 108; t++) for (int c = 0; c < 170; c++) L[w][t][c] = lb.getFloat();
            int[] got = Decoder.argmaxFrames(L, frames, name.equals("2e1d")); int same = 0;
            for (int i = 0; i < frames; i++) if (got[i] == eb.getInt()) same++;
            System.out.println(name + ": " + same + "/" + frames + " frames identical to numpy");
            if (name.equals("2e1d")) { String[] lab = new String[170]; for (int i = 0; i < 170; i++) lab[i] = "c" + i;
                System.out.println("segments: " + Decoder.toSegments(got, lab, 2048 / 22050.0, 3).size()); }
        }
    }
}