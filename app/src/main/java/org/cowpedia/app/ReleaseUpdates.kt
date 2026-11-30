package org.cowpedia.app

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import androidx.work.*
import java.io.File
import java.io.IOException
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import javax.net.ssl.HttpsURLConnection
import org.json.JSONObject

class UpdateFileProvider : FileProvider()

internal object ReleaseUpdates {
    private const val latest = "https://github.com/sabbirmohammad/CowPedia/releases/latest/download"
    private const val downloads = "https://github.com/sabbirmohammad/CowPedia/releases/download"
    private const val maxSize = 128L * 1024 * 1024
    private const val interval = 6L
    private val network = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
    const val ready = "readyCode"

    fun prefs(c: Context) = c.getSharedPreferences("releaseUpdates", Context.MODE_PRIVATE)
    fun apk(c: Context, code: Int) = File(c.filesDir, "updates/CowPedia-$code.apk")

    fun schedule(c: Context) {
        val manager = WorkManager.getInstance(c)
        manager.enqueueUniquePeriodicWork("release-periodic", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<ReleaseWorker>(interval, TimeUnit.HOURS).setConstraints(network).build())
        val prefs = prefs(c)
        val age = System.currentTimeMillis() - prefs.getLong("checkedAt", 0)
        val installedSinceCheck = prefs.getLong("checkedVersion", 0) != installedVersion(c)
        if (installedSinceCheck || age !in 0 until TimeUnit.MINUTES.toMillis(30)) {
            manager.enqueueUniqueWork("release-on-open", ExistingWorkPolicy.KEEP,
                OneTimeWorkRequestBuilder<ReleaseWorker>().setConstraints(network).build())
        }
    }

    private fun connection(url: String): HttpsURLConnection =
        (URL(url).openConnection() as HttpsURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 90000
            useCaches = false
            setRequestProperty("User-Agent", "CowPedia-Android")
        }

    private fun installedVersion(c: Context) = PackageInfoCompat.getLongVersionCode(
        c.packageManager.getPackageInfo(c.packageName, 0)
    )

    @Suppress("DEPRECATION")
    private val signatureFlag get() = if (Build.VERSION.SDK_INT >= 28)
        PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES

    @Suppress("DEPRECATION")
    private fun signers(info: PackageInfo) = if (Build.VERSION.SDK_INT >= 28)
        info.signingInfo?.apkContentsSigners?.toSet().orEmpty() else info.signatures?.toSet().orEmpty()

    @Suppress("DEPRECATION")
    fun trusted(c: Context, file: File, code: Int): Boolean {
        val pm = c.packageManager
        val installed = pm.getPackageInfo(c.packageName, signatureFlag)
        val candidate = pm.getPackageArchiveInfo(file.path, signatureFlag) ?: return false
        val identity = signers(installed)
        return candidate.packageName == c.packageName && code > PackageInfoCompat.getLongVersionCode(installed) &&
            PackageInfoCompat.getLongVersionCode(candidate) == code.toLong() &&
            identity.isNotEmpty() && signers(candidate) == identity
    }

    // Both the periodic and on-open workers can be due at once.
    @Synchronized
    @Suppress("DEPRECATION")
    fun check(c: Context) {
        val prefs = prefs(c)
        val installed = installedVersion(c)
        val dir = File(c.filesDir, "updates")
        val previous = prefs.getInt(ready, 0)
        if (previous > 0 && previous <= installed) {
            prefs.edit().remove(ready).apply()
            apk(c, previous).delete()
        }
        val metadata = connection("$latest/update.json")
        val release = try {
            metadata.inputStream.bufferedReader().use { reader ->
                val json = StringBuilder()
                val buffer = CharArray(512)
                while (true) {
                    val n = reader.read(buffer)
                    if (n < 0) break
                    require(json.length + n <= 4096)
                    json.append(buffer, 0, n)
                }
                JSONObject(json.toString())
            }
        } finally { metadata.disconnect() }
        val code = release.getInt("versionCode")
        val hash = release.getString("sha256")
        require(code > 0 && hash.matches(Regex("[0-9a-f]{64}")))
        if (code > installed && code >= previous && !(previous == code && apk(c, code).isFile)) {
            require(dir.isDirectory || dir.mkdirs())
            val tmp = File.createTempFile("download-", ".apk", dir)
            val remote = connection("$downloads/build-$code/CowPedia.apk")
            try {
                val digest = MessageDigest.getInstance("SHA-256")
                remote.inputStream.use { input ->
                    tmp.outputStream().use { output ->
                        val buffer = ByteArray(65536)
                        var total = 0L
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            total += n
                            require(total <= maxSize)
                            digest.update(buffer, 0, n)
                            output.write(buffer, 0, n)
                        }
                    }
                }
                require(digest.digest().joinToString("") { "%02x".format(it) } == hash)
                require(trusted(c, tmp, code))
                if (!tmp.renameTo(apk(c, code))) throw IOException("Cannot stage update")
                prefs.edit().putInt(ready, code).apply()
                if (previous != code) apk(c, previous).delete()
            } finally {
                remote.disconnect()
                tmp.delete()
            }
        }
        prefs.edit().putLong("checkedAt", System.currentTimeMillis())
            .putLong("checkedVersion", installed).apply()
    }
}

class ReleaseWorker(c: Context, params: WorkerParameters) : Worker(c, params) {
    override fun doWork(): Result = try {
        ReleaseUpdates.check(applicationContext)
        Result.success()
    } catch (failure: IOException) {
        android.util.Log.w("CowPediaUpdate", "Release check deferred", failure)
        if (runAttemptCount < 3) Result.retry() else Result.failure()
    } catch (failure: IllegalArgumentException) {
        android.util.Log.w("CowPediaUpdate", "Release validation failed", failure)
        Result.failure()
    } catch (_: org.json.JSONException) {
        Result.failure()
    }
}
