package io.legado.app.help.config

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.annotation.RequiresApi
import io.legado.app.constant.AppLog
import io.legado.app.constant.PreferKey
import io.legado.app.utils.getPrefString
import io.legado.app.utils.removePref
import splitties.init.appCtx
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * 敏感凭据的静态加密存储（AndroidKeyStore + AES-GCM）。
 *
 * 独立存放于 `legado_secure_prefs.xml`（已在 backup_rules / data_extraction_rules 排除），
 * 避免系统自动备份把本机 KeyStore 密文带到新机导致无法解密（尤其是 WebService 永久 401 锁死）。
 */
object SecurePrefs {

    internal const val PREFS_NAME = "legado_secure_prefs"
    private const val KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "legado.secure_prefs.v1"
    private const val PREFIX = "enc1:"
    private const val BLOB_VERSION: Byte = 1
    private const val IV_BYTES = 12

    private val lock = Any()

    /** 解密结果缓存（key → 明文）。只缓存成功结果，见 [read]。 */
    private val valueCache = HashMap<String, String?>()

    /** KeyStore 里的密钥实例，避免每次加解密都 load + getKey。仅在 [lock] 内访问。 */
    private var cachedKey: SecretKey? = null

    private val prefs: SharedPreferences by lazy {
        appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    /**
     * 读取凭据：优先读专用 SP；若仍在旧默认 SP 中则懒迁移过来。
     * 解密失败返回 null 且不进缓存。
     */
    fun read(key: String): String? = synchronized(lock) {
        valueCache[key]?.let { return it }
        val dedicated = prefs.getString(key, null)
        val stored = dedicated ?: appCtx.getPrefString(key) ?: return null
        val value = if (!stored.startsWith(PREFIX)) {
            stored
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching { decrypt(stored) }.getOrNull() ?: return null
        } else {
            return null
        }
        if (dedicated == null) {
            // 懒迁移：将旧默认 SP 中的凭据搬入专用 SP 并清理旧键
            val toStore = if (stored.startsWith(PREFIX)) {
                stored
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                runCatching { encrypt(value) }.getOrDefault(value)
            } else {
                value
            }
            prefs.edit().putString(key, toStore).apply()
            appCtx.removePref(key)
        }
        valueCache[key] = value
        value
    }

    /**
     * 凭据是否已存储（不尝试解密，fail-closed 判定用）。
     */
    fun isStored(key: String): Boolean =
        !prefs.getString(key, null).isNullOrEmpty() || !appCtx.getPrefString(key).isNullOrEmpty()

    /**
     * 写入凭据：null/空白视为删除；加密失败时降级为明文写入并记日志。
     */
    fun write(key: String, value: String?) {
        if (value.isNullOrBlank()) {
            remove(key)
            return
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            prefs.edit().putString(key, value).apply()
            appCtx.removePref(key)
            synchronized(lock) { valueCache[key] = value }
            return
        }
        synchronized(lock) {
            val encrypted = runCatching { encrypt(value) }.getOrNull()
            if (encrypted != null) {
                prefs.edit().putString(key, encrypted).apply()
            } else {
                AppLog.put("SecurePrefs 加密 $key 失败，已按明文保存")
                prefs.edit().putString(key, value).apply()
            }
            appCtx.removePref(key)
            // 刚写进去的就是明文，直接进缓存，省一次 KeyStore 解密
            valueCache[key] = value
        }
    }

    fun remove(key: String) = synchronized(lock) {
        valueCache.remove(key)
        prefs.edit().remove(key).apply()
        appCtx.removePref(key)
    }

    /**
     * 把历史默认 SP 中的凭据（明文或旧密文）原地迁移到专用 SP 并加密。重复调用安全。
     */
    fun migrateIfNeeded(vararg keys: String) {
        for (key in keys) {
            runCatching {
                synchronized(lock) {
                    val legacy = appCtx.getPrefString(key)
                    if (!legacy.isNullOrBlank()) {
                        if (prefs.getString(key, null).isNullOrEmpty()) {
                            if (legacy.startsWith(PREFIX)) {
                                prefs.edit().putString(key, legacy).apply()
                                appCtx.removePref(key)
                            } else {
                                write(key, legacy)
                            }
                        } else {
                            appCtx.removePref(key)
                        }
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        val existing = prefs.getString(key, null)
                        if (!existing.isNullOrBlank() && !existing.startsWith(PREFIX)) {
                            write(key, existing)
                        }
                    }
                }
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.M)
    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = requireNotNull(cipher.iv)
        val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val blob = ByteArray(2 + iv.size + encrypted.size)
        blob[0] = BLOB_VERSION
        blob[1] = iv.size.toByte()
        System.arraycopy(iv, 0, blob, 2, iv.size)
        System.arraycopy(encrypted, 0, blob, 2 + iv.size, encrypted.size)
        return PREFIX + Base64.encodeToString(blob, Base64.NO_WRAP)
    }

    @RequiresApi(Build.VERSION_CODES.M)
    @Throws(Exception::class)
    private fun decrypt(encoded: String): String {
        val blob = Base64.decode(encoded.removePrefix(PREFIX), Base64.NO_WRAP)
        require(blob.size > 2 + IV_BYTES) { "Invalid encrypted blob" }
        require(blob[0] == BLOB_VERSION) { "Unsupported blob version" }
        val ivLength = blob[1].toInt() and 0xff
        require(ivLength == IV_BYTES && blob.size > 2 + ivLength) { "Invalid blob IV" }
        val iv = blob.copyOfRange(2, 2 + ivLength)
        val encrypted = blob.copyOfRange(2 + ivLength, blob.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(encrypted), Charsets.UTF_8)
    }

    /** 仅在 [lock] 内调用（KeyStore 实例与 [cachedKey] 都不保证线程安全）。 */
    @RequiresApi(Build.VERSION_CODES.M)
    private fun getOrCreateKey(): SecretKey {
        cachedKey?.let { return it }
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        val key = (keyStore.getKey(KEY_ALIAS, null) as? SecretKey) ?: KeyGenerator
            .getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE).run {
                init(
                    KeyGenParameterSpec.Builder(
                        KEY_ALIAS,
                        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                    )
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setRandomizedEncryptionRequired(true)
                        .build()
                )
                generateKey()
            }
        cachedKey = key
        return key
    }

    /** 启动期一次性迁移的全部凭据 key。 */
    val migrateKeys = arrayOf(
        PreferKey.webDavPassword,
        PreferKey.s3SecretKey,
        PreferKey.s3SessionToken,
        PreferKey.aiTavilyApiKey,
        PreferKey.webServiceToken
    )
}
