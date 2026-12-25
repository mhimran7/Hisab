package com.hisabnest.app.ui.common

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File

/**
 * Photo-capture files and the (now fallback-only) external
 * camera intent.
 *
 * Taking a photo happens in-app with CameraX
 * ([InAppCameraCaptureDialog]): on Xiaomi/MIUI the external
 * IMAGE_CAPTURE intent throws SecurityException ("Permission
 * Denial ... OneShotImageCapture ... clip=...") even with the
 * full grant treatment below, so no screen launches it any
 * more. [captureIntent] stays as the hardened fallback
 * implementation — pre-created target file, EXTRA_OUTPUT,
 * ClipData carrying the URI, FLAG_GRANT_READ/WRITE_URI_PERMISSION
 * on the intent, and an explicit grantUriPermission to every
 * package that can handle IMAGE_CAPTURE — in case a future
 * flow needs the system camera again.
 *
 * Capture files live in cacheDir/exports, the one folder the
 * FileProvider exposes (res/xml/file_paths.xml), so the URI
 * handed back to callers reads exactly like the old
 * external-camera URI did.
 */
object CameraCapture {

    /** Creates the capture file the photo will be written to. */
    fun createCaptureFile(context: Context, prefix: String): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(
            dir, prefix + "-" + System.currentTimeMillis() + ".jpg"
        )
        if (!file.exists()) file.createNewFile()
        return file
    }

    /** FileProvider URI for a file from [createCaptureFile]. */
    fun uriForFile(context: Context, file: File): Uri =
        FileProvider.getUriForFile(
            context, context.packageName + ".fileprovider", file
        )

    /** Creates the capture file and returns its FileProvider URI. */
    fun createCaptureUri(context: Context, prefix: String): Uri =
        uriForFile(context, createCaptureFile(context, prefix))

    /**
     * ACTION_IMAGE_CAPTURE intent writing into [uri], with the
     * write grant delivered every way Android allows. Not
     * launched by any screen today (MIUI rejects it — see the
     * class doc); kept as the correct fallback implementation.
     */
    fun captureIntent(context: Context, uri: Uri): Intent {
        val grant = Intent.FLAG_GRANT_READ_URI_PERMISSION or
            Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
            .putExtra(MediaStore.EXTRA_OUTPUT, uri)
            .addFlags(grant)
        // The grant flags only cover URIs in ClipData (and the
        // intent data), never extras like EXTRA_OUTPUT alone.
        intent.clipData = ClipData.newRawUri("capture", uri)
        // Explicit per-package grants: intent flags alone are
        // dropped by some OEM camera apps. Query WITHOUT
        // MATCH_DEFAULT_ONLY so a handler whose intent filter
        // lacks CATEGORY_DEFAULT (MIUI's OneShotImageCapture)
        // still receives the grant, and add the resolved
        // default handler for good measure.
        val packages = linkedSetOf<String>()
        runCatching {
            val handlers = if (Build.VERSION.SDK_INT >= 33) {
                context.packageManager.queryIntentActivities(
                    intent,
                    PackageManager.ResolveInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.queryIntentActivities(intent, 0)
            }
            handlers.forEach { packages += it.activityInfo.packageName }
            val resolved = if (Build.VERSION.SDK_INT >= 33) {
                context.packageManager.resolveActivity(
                    intent,
                    PackageManager.ResolveInfoFlags.of(
                        PackageManager.MATCH_DEFAULT_ONLY.toLong()
                    )
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.resolveActivity(
                    intent, PackageManager.MATCH_DEFAULT_ONLY
                )
            }
            resolved?.activityInfo?.packageName?.let { packages += it }
        }
        packages.forEach { packageName ->
            runCatching {
                context.grantUriPermission(packageName, uri, grant)
            }
        }
        return intent
    }

    /**
     * True when the capture file actually received photo bytes.
     * Some cameras return RESULT_CANCELED even after writing,
     * so the file, not the result code, is the truth.
     */
    fun captureHasPhoto(context: Context, uri: Uri): Boolean =
        runCatching {
            context.contentResolver.openInputStream(uri)
                ?.use { it.read() != -1 } == true
        }.getOrDefault(false)

    /** Short real error detail for the UI; never a secret. */
    fun errorDetail(error: Throwable): String =
        (error.javaClass.simpleName + ": " +
            (error.message ?: "")).trim().take(160)
}
