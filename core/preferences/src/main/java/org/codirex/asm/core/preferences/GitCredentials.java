package org.codirex.asm.core.preferences;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Access tokens for git hosts, one per host name (ADR-0044). Each token is encrypted with an AES-GCM
 * key that lives in the Android Keystore, so the stored text is useless without this app on this
 * device. A failure of the keystore never throws: the token is then simply not found.
 */
public final class GitCredentials {

  private static final String FILE = "git_credentials";
  private static final String ALIAS = "asm_git_tokens";
  private static final String PROVIDER = "AndroidKeyStore";
  private static final String PREFIX = "token.";

  private final SharedPreferences store;

  public GitCredentials(Context context) {
    this.store = context.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
  }

  /** Keeps {@code token} for {@code host}; an empty token removes the entry. */
  public void save(String host, String token) {
    String key = key(host);
    if (key == null) {
      return;
    }
    if (token == null || token.trim().isEmpty()) {
      store.edit().remove(key).apply();
      return;
    }
    try {
      Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
      cipher.init(Cipher.ENCRYPT_MODE, secretKey());
      byte[] encrypted = cipher.doFinal(token.trim().getBytes(StandardCharsets.UTF_8));
      byte[] iv = cipher.getIV();
      String value =
          Base64.encodeToString(iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(encrypted, Base64.NO_WRAP);
      store.edit().putString(key, value).apply();
    } catch (Exception ignored) {
      // The keystore is not usable: nothing is stored.
    }
  }

  /** The token of {@code host}, or null if there is none or it cannot be read. */
  public String token(String host) {
    String key = key(host);
    String value = key == null ? null : store.getString(key, null);
    if (value == null) {
      return null;
    }
    try {
      int colon = value.indexOf(':');
      byte[] iv = Base64.decode(value.substring(0, colon), Base64.NO_WRAP);
      byte[] encrypted = Base64.decode(value.substring(colon + 1), Base64.NO_WRAP);
      Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
      cipher.init(Cipher.DECRYPT_MODE, secretKey(), new GCMParameterSpec(128, iv));
      return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
    } catch (Exception e) {
      return null;
    }
  }

  /** The hosts that have a token, sorted. */
  public List<String> hosts() {
    List<String> hosts = new ArrayList<>();
    for (String key : store.getAll().keySet()) {
      if (key.startsWith(PREFIX)) {
        hosts.add(key.substring(PREFIX.length()));
      }
    }
    Collections.sort(hosts);
    return hosts;
  }

  public void remove(String host) {
    String key = key(host);
    if (key != null) {
      store.edit().remove(key).apply();
    }
  }

  /** The preference key of a host name, or null for something that is not a host name. */
  static String key(String host) {
    if (host == null) {
      return null;
    }
    String h = host.trim().toLowerCase(Locale.ROOT);
    return h.matches("[a-z0-9.-]{1,253}") ? PREFIX + h : null;
  }

  private static SecretKey secretKey() throws Exception {
    KeyStore keys = KeyStore.getInstance(PROVIDER);
    keys.load(null);
    if (keys.containsAlias(ALIAS)) {
      return (SecretKey) keys.getKey(ALIAS, null);
    }
    KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER);
    generator.init(
        new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build());
    return generator.generateKey();
  }
}
