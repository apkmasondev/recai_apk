package com.example.recai.data.local.preferences

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Szyfrowanie klucza API algorytmem AES-256-GCM kluczem trzymanym
 * w systemowym AndroidKeyStore.
 *
 * Zastepuje biblioteke androidx.security:security-crypto, ktora byla uzywana
 * w wersji 1.1.0-alpha06 i zostala przez Google oznaczona jako wycofywana.
 * Material klucza nigdy nie opuszcza Keystore - aplikacja dostaje wylacznie
 * uchwyt, a na urzadzeniach z odpowiednim sprzetem operacje wykonuje TEE.
 *
 * Format zapisu: Base64(IV ‖ ciphertext ‖ tag). IV jest generowany losowo dla
 * kazdego zapisu (setRandomizedEncryptionRequired), wiec ten sam klucz API
 * zaszyfrowany dwa razy da rozne wyniki - to zamierzone i wymagane dla GCM.
 */
@Singleton
class CryptoManager @Inject constructor() {

    private val keyStore: KeyStore by lazy {
        KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    }

    private fun getOrCreateKey(): SecretKey {
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }

        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(KEY_SIZE_BITS)
            .setRandomizedEncryptionRequired(true)
            .build()

        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            .apply { init(spec) }
            .generateKey()
    }

    /** @return zaszyfrowana wartosc w Base64 albo null, gdy Keystore zawiodl. */
    fun encrypt(plainText: String): String? = runCatching {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        require(iv.size == IV_LENGTH_BYTES) { "Nieoczekiwana dlugosc IV: ${iv.size}" }
        val cipherText = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        Base64.encodeToString(iv + cipherText, Base64.NO_WRAP)
    }.onFailure { Log.e(TAG, "Szyfrowanie nie powiodlo sie", it) }.getOrNull()

    /**
     * @return odszyfrowany tekst albo null, gdy dane sa uszkodzone lub klucz
     *   przestal byc wazny (np. po przywroceniu kopii zapasowej na inne
     *   urzadzenie albo po zmianie blokady ekranu).
     */
    fun decrypt(stored: String): String? = runCatching {
        val bytes = Base64.decode(stored, Base64.NO_WRAP)
        if (bytes.size <= IV_LENGTH_BYTES) return null

        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            getOrCreateKey(),
            GCMParameterSpec(TAG_LENGTH_BITS, bytes, 0, IV_LENGTH_BYTES)
        )
        val plain = cipher.doFinal(bytes, IV_LENGTH_BYTES, bytes.size - IV_LENGTH_BYTES)
        String(plain, Charsets.UTF_8)
    }.onFailure { Log.w(TAG, "Odszyfrowanie nie powiodlo sie - dane uznane za nieodzyskiwalne", it) }
        .getOrNull()

    /** Usuwa klucz z Keystore. Po tej operacji istniejacy szyfrogram jest bezuzyteczny. */
    fun clearKey() {
        runCatching { keyStore.deleteEntry(KEY_ALIAS) }
            .onFailure { Log.w(TAG, "Nie udalo sie usunac klucza z Keystore", it) }
    }

    private companion object {
        const val TAG = "CryptoManager"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "recai_api_key_v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val KEY_SIZE_BITS = 256

        /** GCM uzywa 96-bitowego IV - to wartosc zalecana przez NIST SP 800-38D. */
        const val IV_LENGTH_BYTES = 12
        const val TAG_LENGTH_BITS = 128
    }
}
