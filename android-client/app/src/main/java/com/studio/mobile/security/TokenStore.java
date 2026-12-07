package com.studio.mobile.security;

import android.content.*;
import android.security.keystore.*;
import android.util.Base64;
import java.security.KeyStore;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;

public class TokenStore {
  private final SharedPreferences prefs;
  private static final String ALIAS = "studio_refresh";

  public TokenStore(Context context) {
    prefs = context.getSharedPreferences("studio_session", 0);
  }

  private SecretKey key() throws Exception {
    KeyStore store = KeyStore.getInstance("AndroidKeyStore");
    store.load(null);
    if (store.containsAlias(ALIAS)) return (SecretKey) store.getKey(ALIAS, null);
    KeyGenerator gen = KeyGenerator.getInstance("AES", "AndroidKeyStore");
    gen.init(
        new KeyGenParameterSpec.Builder(
                ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes("GCM")
            .setEncryptionPaddings("NoPadding")
            .build());
    return gen.generateKey();
  }

  public String read() throws Exception {
    if (!prefs.contains("cipher")) return null;
    Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
    c.init(
        Cipher.DECRYPT_MODE,
        key(),
        new GCMParameterSpec(128, Base64.decode(prefs.getString("iv", ""), 0)));
    return new String(
        c.doFinal(Base64.decode(prefs.getString("cipher", ""), 0)),
        java.nio.charset.StandardCharsets.UTF_8);
  }

  public void save(String token) throws Exception {
    Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
    c.init(Cipher.ENCRYPT_MODE, key());
    byte[] encrypted = c.doFinal(token.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    if (!prefs
        .edit()
        .putString("cipher", Base64.encodeToString(encrypted, 2))
        .putString("iv", Base64.encodeToString(c.getIV(), 2))
        .commit()) throw new java.io.IOException("Ошибка сохранения сессии");
  }

  public void clear() {
    prefs.edit().clear().commit();
  }
}
