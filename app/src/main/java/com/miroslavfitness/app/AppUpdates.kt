package com.miroslavfitness.app

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

internal const val RELEASE_CERT = "b8e291990ef478e92a5fea76ee4d063936d11f491ae8bd0b321065d61c09f422"
private const val REPO = "https://github.com/smoc1983-web/MiroslavFitness/releases"
private const val MAX_APK = 80L * 1024 * 1024

internal data class AvailableUpdate(val version: String, val code: Long, val sha: String, val url: String)

internal fun parseUpdate(json: String, installed: Long): AvailableUpdate? {
    val o = JSONObject(json)
    require(o.getInt("schema") == 1 && o.getString("package") == "com.miroslavfitness.app")
    val code = o.getLong("versionCode")
    val version = o.getString("versionName")
    val sha = o.getString("sha256").lowercase()
    require(version.matches(Regex("[0-9]+\\.[0-9]+\\.[0-9]+")))
    require(sha.matches(Regex("[a-f0-9]{64}")) && code > 0)
    require(o.getString("certificateSha256").lowercase() == RELEASE_CERT)
    val url = "$REPO/download/v$version/MiroslavFitness.apk"
    require(o.getString("apkUrl") == url)
    return if (code > installed) AvailableUpdate(version, code, sha, url) else null
}

internal fun InputStream.readLimited(max: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(4096)
    while (out.size() <= max) {
        val n = read(buffer, 0, minOf(buffer.size, max + 1 - out.size()))
        if (n < 0) break
        out.write(buffer, 0, n)
    }
    require(out.size() <= max) { "Файл слишком большой." }
    return out.toByteArray()
}

@Suppress("DEPRECATION")
internal object AppUpdates {
    private fun flags() = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
    private fun version(p: PackageInfo): Long = if (Build.VERSION.SDK_INT >= 28) p.longVersionCode else p.versionCode.toLong()
    private fun hex(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it.toInt() and 255) }
    private fun certs(p: PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= 28) p.signingInfo?.apkContentsSigners else p.signatures
        return signatures.orEmpty().map { hex(MessageDigest.getInstance("SHA-256").digest(it.toByteArray())) }.toSet()
    }
    private fun installed(context: Context) = context.packageManager.getPackageInfo(context.packageName, flags())
    fun isRelease(context: Context) = certs(installed(context)) == setOf(RELEASE_CERT)
    private fun connection(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 30000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "MiroslavFitness")
        }
    suspend fun check(context: Context): AvailableUpdate? = withContext(Dispatchers.IO) {
        val c = connection("$REPO/latest/download/update.json")
        try {
            if (c.responseCode == 404) throw IllegalStateException("Подписанный релиз ещё не опубликован.")
            require(c.responseCode == 200) { "GitHub: HTTP ${c.responseCode}" }
            val raw = c.inputStream.use { it.readLimited(65536) }
            parseUpdate(raw.toString(Charsets.UTF_8), version(installed(context)))
        } finally { c.disconnect() }
    }
    private fun verifyApk(context: Context, apk: File, update: AvailableUpdate) {
        val candidate = context.packageManager.getPackageArchiveInfo(apk.absolutePath, flags())
            ?: error("Не удалось прочитать APK.")
        require(candidate.packageName == context.packageName && version(candidate) == update.code &&
            version(candidate) > version(installed(context))) { "Неверная версия или пакет." }
        require(certs(candidate) == setOf(RELEASE_CERT)) { "Подпись APK не совпадает." }
    }
    suspend fun download(context: Context, update: AvailableUpdate): File = withContext(Dispatchers.IO) {
        require(isRelease(context)) { "Тестовая подпись: сначала установите официальный релиз." }
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val temp = File.createTempFile("pending-", ".tmp", dir)
        val apk = File(dir, "MiroslavFitness-${update.code}.apk")
        val c = connection(update.url)
        try {
            require(c.responseCode == 200) { "GitHub: HTTP ${c.responseCode}" }
            val digest = MessageDigest.getInstance("SHA-256")
            var total = 0L
            c.inputStream.use { input -> temp.outputStream().use { out ->
                val buffer = ByteArray(65536)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    total += n
                    require(total <= MAX_APK) { "Размер обновления превышает лимит." }
                    digest.update(buffer, 0, n)
                    out.write(buffer, 0, n)
                }
            } }
            require(hex(digest.digest()) == update.sha) { "Контрольная сумма APK не совпадает." }
            apk.delete()
            require(temp.renameTo(apk)) { "Не удалось сохранить APK." }
            verifyApk(context, apk, update)
            apk
        } catch (e: Exception) {
            apk.delete()
            throw e
        } finally { temp.delete(); c.disconnect() }
    }
    fun install(context: Context, apk: File, update: AvailableUpdate) {
        require(isRelease(context)) { "Нужна официальная подпись." }
        verifyApk(context, apk, update)
        require(context.packageManager.canRequestPackageInstalls()) { "Разрешите установку обновлений." }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
        context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
    }
    fun allowInstall(context: Context) {
        context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
