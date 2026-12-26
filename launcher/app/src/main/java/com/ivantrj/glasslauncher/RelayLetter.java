package com.ivantrj.glasslauncher;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * The key shared by the TV and the phone far away: from it come the pass shown to the relay and
 * the key that opens the notes. The relay never sees the second one. Same as relay/public/letter.js.
 */
final class RelayLetter {

    private static final int IV = 12, TAG_BITS = 128;
    private static final SecureRandom RANDOM = new SecureRandom();

    /** Shown to the relay to be let in. */
    final String door;
    private final SecretKeySpec seal;

    /** {@code key} is 32 bytes, written in 43 characters. */
    RelayLetter(String key) throws GeneralSecurityException {
        byte[] root = Base64.getUrlDecoder().decode(key);
        if (root.length != 32) throw new GeneralSecurityException("key");
        door = Base64.getUrlEncoder().withoutPadding().encodeToString(from(root, "door"));
        seal = new SecretKeySpec(from(root, "seal"), "AES");
    }

    private static byte[] from(byte[] root, String name) throws GeneralSecurityException {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(root, "HmacSHA256"));
        return mac.doFinal(name.getBytes(StandardCharsets.UTF_8));
    }

    /** A new key for the family. */
    static String newKey() { return Base64.getUrlEncoder().withoutPadding().encodeToString(random(32)); }

    /** All the relay keeps of the key: the hash of the pass, enough to know the family again (tools/relay.py does the same). */
    String doorHash() throws GeneralSecurityException {
        StringBuilder hex = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-256").digest(door.getBytes(StandardCharsets.US_ASCII))) hex.append(String.format("%02x", b));
        return hex.toString();
    }

    static String newId() { return Base64.getUrlEncoder().withoutPadding().encodeToString(random(16)); }

    private static byte[] random(int n) {
        byte[] b = new byte[n];
        RANDOM.nextBytes(b);
        return b;
    }

    /** A greeting for the phone, in base64. Its id is marked, so that it can never pass for a note. */
    String sealWave(String id, byte[] plain) throws GeneralSecurityException { return sealWave(id, plain, random(IV)); }

    String sealWave(String id, byte[] plain, byte[] iv) throws GeneralSecurityException { return seal("wave:" + id, plain, iv); }

    /** Who lives here, for the phones: marked as well. */
    String sealHouse(String id, byte[] plain) throws GeneralSecurityException { return sealHouse(id, plain, random(IV)); }

    String sealHouse(String id, byte[] plain, byte[] iv) throws GeneralSecurityException { return seal("house:" + id, plain, iv); }

    private String seal(String mark, byte[] plain, byte[] iv) throws GeneralSecurityException {
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, seal, new GCMParameterSpec(TAG_BITS, iv));
        c.updateAAD(mark.getBytes(StandardCharsets.UTF_8));
        byte[] shut = c.doFinal(plain), all = Arrays.copyOf(iv, IV + shut.length);
        System.arraycopy(shut, 0, all, IV, shut.length);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(all);
    }

    /** Null when it was not sealed with this key, under this id. */
    byte[] open(String id, byte[] sealed) {
        if (sealed.length <= IV) return null;
        try {
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, seal, new GCMParameterSpec(TAG_BITS, sealed, 0, IV));
            c.updateAAD(id.getBytes(StandardCharsets.UTF_8));
            return c.doFinal(sealed, IV, sealed.length - IV);
        } catch (GeneralSecurityException e) {
            return null;
        }
    }
}
