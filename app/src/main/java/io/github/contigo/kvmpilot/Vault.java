package io.github.contigo.kvmpilot;

import android.content.*;
import android.security.keystore.*;
import android.util.Base64;
import java.security.KeyStore;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import org.json.JSONArray;
import static java.nio.charset.StandardCharsets.UTF_8;

final class Vault {
    private static final String ALIAS = "profiles-v1";
    private final SharedPreferences prefs;
    private final SecretKey key;

    Vault(Context context) throws Exception {
        prefs = context.getSharedPreferences("profiles", Context.MODE_PRIVATE);
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if (store.containsAlias(ALIAS)) {
            key = (SecretKey) store.getKey(ALIAS, null);
        } else {
            if (prefs.contains("data")) throw new IllegalStateException();
            KeyGenerator gen = KeyGenerator.getInstance("AES", "AndroidKeyStore");
            gen.init(new KeyGenParameterSpec.Builder(ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes("GCM").setEncryptionPaddings("NoPadding").build());
            key = gen.generateKey();
        }
    }

    JSONArray read() throws Exception {
        if (!prefs.contains("data")) return new JSONArray();
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128,
                Base64.decode(prefs.getString("iv", ""), Base64.NO_WRAP)));
        byte[] data = Base64.decode(prefs.getString("data", ""), Base64.NO_WRAP);
        return new JSONArray(new String(cipher.doFinal(data), UTF_8));
    }

    void write(JSONArray profiles) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key);
        byte[] data = cipher.doFinal(profiles.toString().getBytes(UTF_8));
        if (!prefs.edit().putString("iv", Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP))
                .putString("data", Base64.encodeToString(data, Base64.NO_WRAP)).commit())
            throw new java.io.IOException();
    }
}
