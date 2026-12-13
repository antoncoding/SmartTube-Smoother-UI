package com.liskovsoft.smartyoutubetv2.tv.ui.playback;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.AtomicFile;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.*;
import javax.crypto.Cipher;

public final class CaptionKey {
    private static final String ALIAS = "deepseek-captions-v1";
    private static final String CIPHER = "RSA/ECB/OAEPWithSHA-1AndMGF1Padding";
    private CaptionKey() {}
    public static synchronized void prepare(Context c) throws Exception {
        KeyStore keys = KeyStore.getInstance("AndroidKeyStore");
        keys.load(null);
        if (!keys.containsAlias(ALIAS)) {
            KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA", "AndroidKeyStore");
            gen.initialize(new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_DECRYPT)
                .setKeySize(2048).setDigests(KeyProperties.DIGEST_SHA1)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_RSA_OAEP).build());
            gen.generateKeyPair();
        }
        File folder = c.getExternalFilesDir(null);
        if (folder != null) {
            Files.write(new File(folder, "caption-key-public.der").toPath(), keys.getCertificate(ALIAS).getPublicKey().getEncoded());
        }
    }
    static synchronized String get(Context c) throws Exception {
        KeyStore keys = KeyStore.getInstance("AndroidKeyStore");
        keys.load(null);
        File external = c.getExternalFilesDir(null);
        File incoming = external == null ? null : new File(external, "caption-key.sealed");
        AtomicFile saved = new AtomicFile(new File(c.getNoBackupFilesDir(), "caption-key.sealed"));
        boolean importKey = incoming != null && incoming.isFile() && incoming.length() == 256;
        byte[] data = importKey ? Files.readAllBytes(incoming.toPath()) : saved.readFully();
        Cipher cipher = Cipher.getInstance(CIPHER);
        cipher.init(Cipher.DECRYPT_MODE, keys.getKey(ALIAS, null));
        String key = new String(cipher.doFinal(data), StandardCharsets.UTF_8).trim();
        if (!key.matches("sk-[A-Za-z0-9_-]+")) throw new IOException("Invalid credential");
        if (importKey) {
            FileOutputStream out = saved.startWrite();
            try { out.write(data); saved.finishWrite(out); } catch (IOException e) { saved.failWrite(out); throw e; }
            incoming.delete();
        }
        return key;
    }
}
