import com.android.tools.smali.baksmali.Baksmali;
import com.android.tools.smali.baksmali.BaksmaliOptions;
import com.android.tools.smali.dexlib2.DexFileFactory;
import com.android.tools.smali.dexlib2.Opcodes;
import com.android.tools.smali.dexlib2.iface.DexFile;
import com.android.tools.smali.dexlib2.iface.MultiDexContainer;
import java.io.File;
public class Bak {
    public static void main(String[] a) throws Exception {
        MultiDexContainer<? extends DexFile> c = DexFileFactory.loadDexContainer(new File(a[0]), Opcodes.forApi(19));
        DexFile d = c.getEntry(c.getDexEntryNames().get(0));
        BaksmaliOptions o = new BaksmaliOptions();
        Baksmali.disassembleDexFile(d, new File(a[1]), 1, o);
    }
}