import com.tiles.rhythm.*;
import java.nio.file.*;
public class T { public static void main(String[] a) throws Exception {
  Song s = MidiSongBuilder.build(Files.readAllBytes(Paths.get("t/test.mid")), "test");
  int[] c = new int[3]; int holds=0;
  for (Song.Note n : s.notes){ c[n.col]++; if(n.hold) holds++; }
  System.out.println("tiles="+s.notes.size()+" cols="+c[0]+"/"+c[1]+"/"+c[2]+" holds="+holds+" backing="+s.backing.size()+" endMs="+s.endMs);
  System.out.println("first="+s.notes.get(0).timeMs+" second="+s.notes.get(1).timeMs+" last="+s.notes.get(s.notes.size()-1).timeMs);
}}