package com.example.miauto

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.MessageDigest

class SecurityManager(context: Context) {

    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val sharedPreferences = EncryptedSharedPreferences.create(
        context,
        "secret_shared_prefs",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    private fun hashPin(pin: String): String {
        val bytes = MessageDigest.getInstance("SHA-256")
            .digest(pin.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun savePin(pin: String) {
        val hashedPin = hashPin(pin)
        sharedPreferences.edit().putString("user_pin", hashedPin).apply()
    }

    private fun getStoredHash(): String? {
        return sharedPreferences.getString("user_pin", null as String?)
    }

    fun verifyPin(inputPin: String): Boolean {
        val storedHash = getStoredHash() ?: return false
        return hashPin(inputPin) == storedHash
    }

    fun hasPin(): Boolean {
        return getStoredHash() != null
    }

    // Punto 4: Función para borrar el PIN y permitir cambio
    fun deletePin() {
        sharedPreferences.edit().remove("user_pin").apply()
    }
}