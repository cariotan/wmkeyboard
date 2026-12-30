package com.wasimaster.wmkeyboard.core.settings

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import androidx.core.content.FileProvider
import com.wasimaster.wmkeyboard.core.settings.sink.BackupLog
import com.wasimaster.wmkeyboard.core.util.runCancellable
import java.io.BufferedOutputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * One-tap backup export directly into the public Downloads folder without
 * opening Android's document picker.
 *
 * Uses the exact same export preferences as Backup → Export to a file
 * ([AutoBackupSettings.exportSectionSet], [AutoBackupSettings.includeSecrets],
 * and passphrase sealing when Protect with a passphrase is on).
 *
 * On Android 10+ (API 29+), writes through [MediaStore.Downloads] with
 * `IS_PENDING`, which needs no storage permission. On Android 9 and below,
 * writes directly to `Environment.DIRECTORY_DOWNLOADS` (deleting any partial
 * file if the write fails).
 */
object BackupDownloadsExport {

    /** Shared [com.wasimaster.wmkeyboard.core.notify.BackgroundTasks] key with BackupScreens. */
    const val TASK_KEY = "settings-export"

    sealed interface Result {
        data class Done(
            val fileName: String,
            val encrypted: Boolean,
            val includeSecrets: Boolean,
            val skipped: Set<ConfigBackup.Section>,
            val locationsOmitted: Boolean,
            val uri: Uri? = null,
            val mimeType: String = mimeType(encrypted),
        ) : Result

        data object NothingSelected : Result
        data class Failed(val error: Throwable) : Result
    }

    /** Whether a manual export seals the bundle under the backup passphrase. */
    fun isSealed(auto: AutoBackupSettings): Boolean =
        auto.encrypt && auto.passphrase.isNotEmpty() && auto.kdfSalt.isNotEmpty()

    /** Datestamped filename matching Backup → Export to a file. */
    fun fileName(nowMs: Long, sealed: Boolean): String {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date(nowMs))
        val ext = if (sealed) ConfigBackup.ENCRYPTED_FILE_EXTENSION else ConfigBackup.FILE_EXTENSION
        return "wmkeyboard-backup-$stamp.$ext"
    }

    fun mimeType(sealed: Boolean): String =
        if (sealed) ConfigBackup.ENCRYPTED_MIME_TYPE else ConfigBackup.MIME_TYPE

    /** Builds a chooser intent for sharing an exported backup file to another app. */
    fun shareIntent(
        uri: Uri,
        fileName: String,
        mimeType: String,
        chooserTitle: CharSequence? = null,
    ): Intent {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TITLE, fileName)
            clipData = ClipData.newRawUri(fileName, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(send, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    suspend fun export(
        context: Context,
        repository: SettingsRepository,
        auto: AutoBackupSettings,
        nowMs: Long = System.currentTimeMillis(),
    ): Result {
        val requested = auto.exportSectionSet
        if (requested.isEmpty()) return Result.NothingSelected

        val app = context.applicationContext
        val includeSecrets = auto.includeSecrets
        val sealed = isSealed(auto)
        val name = fileName(nowMs, sealed)
        val mime = mimeType(sealed)
        val (versionCode, versionName) = appVersion(app)

        var skipped = emptySet<ConfigBackup.Section>()
        var exportedUri: Uri? = null
        val written = runCancellable {
            withContext(Dispatchers.IO) {
                skipped = AutoBackupRunner.exportSectionsToDrop(repository, requested)
                val sections = requested - skipped
                if (sections.isEmpty()) throw IOException("no exportable sections left")
                exportedUri = writeToDownloads(app, name, mime) { raw ->
                    BufferedOutputStream(raw).use { file ->
                        suspend fun bundleTo(out: OutputStream) = repository.exportConfigTo(
                            out = out,
                            sections = sections,
                            includeSecrets = includeSecrets,
                            appVersion = versionCode,
                            appVersionName = versionName,
                            // Locked notes ride only in an encrypted file (#560).
                            encrypted = sealed,
                        )
                        if (sealed) {
                            BackupCrypto.encrypting(
                                out = file,
                                passphrase = auto.passphrase.toCharArray(),
                                salt = Base64.decode(auto.kdfSalt, Base64.NO_WRAP),
                            ).buffered().use { bundleTo(it) }
                        } else {
                            bundleTo(file)
                        }
                    }
                }
            }
        }
        val err = written.exceptionOrNull()
        if (err != null) {
            BackupLog.w("export to downloads failed", err)
            return Result.Failed(err)
        }
        return Result.Done(
            fileName = name,
            encrypted = sealed,
            includeSecrets = includeSecrets,
            skipped = skipped,
            locationsOmitted = ConfigBackup.Section.SETTINGS in requested &&
                !includeSecrets &&
                auto.locations.isNotEmpty(),
            uri = exportedUri,
            mimeType = mime,
        )
    }

    private suspend fun writeToDownloads(
        app: Context,
        fileName: String,
        mimeType: String,
        write: suspend (OutputStream) -> Unit,
    ): Uri? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            writeViaMediaStore(app, fileName, mimeType, write)
        } else {
            writeViaLegacyDownloads(app, fileName, write)
        }
    }

    private suspend fun writeViaMediaStore(
        app: Context,
        fileName: String,
        mimeType: String,
        write: suspend (OutputStream) -> Unit,
    ): Uri {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            throw IOException("MediaStore.Downloads requires Android 10+")
        }
        val resolver = app.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(MediaStore.Downloads.MIME_TYPE, mimeType)
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("could not create Downloads entry for $fileName")
        try {
            val out = resolver.openOutputStream(uri)
                ?: throw IOException("could not open output stream for $uri")
            out.use { write(it) }
            val ready = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
            resolver.update(uri, ready, null, null)
            return uri
        } catch (t: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            throw t
        }
    }

    private suspend fun writeViaLegacyDownloads(
        app: Context,
        fileName: String,
        write: suspend (OutputStream) -> Unit,
    ): Uri? {
        @Suppress("DEPRECATION")
        val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        if (!dir.exists() && !dir.mkdirs()) {
            throw IOException("could not create Downloads directory")
        }
        val target = uniqueFile(dir, fileName)
        try {
            target.outputStream().use { write(it) }
        } catch (t: Throwable) {
            runCatching { target.delete() }
            throw t
        }
        return runCatching {
            FileProvider.getUriForFile(app, "${app.packageName}.clipboard", target)
        }.getOrNull()
    }

    internal fun uniqueFile(dir: File, fileName: String): File {
        var candidate = File(dir, fileName)
        var n = 1
        while (candidate.exists()) {
            val dot = fileName.lastIndexOf('.')
            val numbered = if (dot > 0) {
                "${fileName.substring(0, dot)} ($n)${fileName.substring(dot)}"
            } else {
                "$fileName ($n)"
            }
            candidate = File(dir, numbered)
            n++
        }
        return candidate
    }

    private fun appVersion(appContext: Context): Pair<Int, String> = runCatching {
        val info = appContext.packageManager.getPackageInfo(appContext.packageName, 0)
        @Suppress("DEPRECATION")
        info.versionCode to info.versionName.orEmpty()
    }.getOrDefault(0 to "")
}
