import jdk.security.jarsigner.JarSigner;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.cert.Certificate;
import java.io.*;
import java.util.zip.ZipFile;

public class SignRunner2 {
    public static void main(String[] args) throws Exception {
        String keystorePath = args[0];
        String storePass = args[1];
        String alias = args[2];
        String inApk = args[3];
        String outApk = args[4];

        KeyStore ks = KeyStore.getInstance("JKS");
        try (FileInputStream fis = new FileInputStream(keystorePath)) {
            ks.load(fis, storePass.toCharArray());
        }
        PrivateKey privateKey = (PrivateKey) ks.getKey(alias, storePass.toCharArray());
        Certificate[] chain = ks.getCertificateChain(alias);
        KeyStore.PrivateKeyEntry entry = new KeyStore.PrivateKeyEntry(privateKey, chain);

        JarSigner signer = new JarSigner.Builder(entry)
                .digestAlgorithm("SHA-256")
                .signatureAlgorithm("SHA256withRSA")
                .build();

        try (ZipFile zf = new ZipFile(inApk);
             FileOutputStream fos = new FileOutputStream(outApk)) {
            signer.sign(zf, fos);
        }
        System.out.println("SIGN_SUCCESS");
    }
}