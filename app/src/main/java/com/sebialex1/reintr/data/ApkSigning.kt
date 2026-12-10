package com.sebialex1.reintr.data

import android.content.Context
import com.android.apksig.ApkSigner
import com.sebialex1.reintr.shizuku.ShizukuGateway
import java.io.File
import java.io.FileInputStream
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.X509Certificate

/**
 * Signs APKs on-device with the user's keystore so the result can update an
 * app that was previously installed with the same key. The keystore lives
 * outside the app in external files storage.
 */
object ApkSigning {
    data class Key(
        val keystore: File,
        val alias: String,
        val storePassword: CharArray,
        val keyPassword: CharArray,
    )

    fun signingDir(context: Context) = File(context.getExternalFilesDir(null), "signing")

    suspend fun loadKey(context: Context): Key? {
        val dir = signingDir(context)
        val keystore = File(dir, "reintr.jks")
        if (!keystore.exists()) {
            // Import the user's key from shared storage once, through Shizuku.
            ShizukuGateway.shell(
                "mkdir -p \"${dir.absolutePath}\" && " +
                    "cp -f /sdcard/reIntr/signing/reintr.jks \"${dir.absolutePath}/reintr.jks\" && " +
                    "cp -f /sdcard/reIntr/signing/credentials.txt \"${dir.absolutePath}/credentials.txt\""
            )
        }
        if (!keystore.exists()) return null

        val credentials = File(dir, "credentials.txt")
        val values = if (credentials.exists()) {
            credentials.readLines().mapNotNull { line ->
                val index = line.indexOf('=')
                if (index > 0) line.substring(0, index) to line.substring(index + 1) else null
            }.toMap()
        } else {
            emptyMap()
        }

        val storePassword = values["REINTR_STORE_PASSWORD"] ?: return null
        val keyPassword = values["REINTR_KEY_PASSWORD"] ?: storePassword
        val alias = values["REINTR_KEY_ALIAS"] ?: "reintr"
        return Key(keystore, alias, storePassword.toCharArray(), keyPassword.toCharArray())
    }

    fun sign(input: File, output: File, key: Key) {
        val type = if (key.keystore.extension.equals("p12", true) || key.keystore.extension.equals("pfx", true)) {
            "PKCS12"
        } else {
            "JKS"
        }
        val keystore = KeyStore.getInstance(type)
        FileInputStream(key.keystore).use { keystore.load(it, key.storePassword) }

        val privateKey = keystore.getKey(key.alias, key.keyPassword) as PrivateKey
        val chain = keystore.getCertificateChain(key.alias).map { it as X509Certificate }
        val signer = ApkSigner.SignerConfig.Builder(key.alias, privateKey, chain).build()

        ApkSigner.Builder(listOf(signer))
            .setInputApk(input)
            .setOutputApk(output)
            .setV1SigningEnabled(false)
            .setV2SigningEnabled(true)
            .setV3SigningEnabled(true)
            .build()
            .sign()
    }
}
