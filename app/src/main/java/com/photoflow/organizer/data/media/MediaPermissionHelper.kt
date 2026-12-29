package com.photoflow.organizer.data.media

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat

enum class MediaPermissionState {
    /** Full access to all device images. */
    GRANTED_ALL,
    /** Android 14+ user-selected partial photo access. */
    GRANTED_PARTIAL,
    /** Denied or revoked by the user. */
    DENIED
}

object MediaPermissionHelper {

    fun getPermissionState(context: Context): MediaPermissionState {
        val sdkInt = Build.VERSION.SDK_INT
        val hasReadMediaImages = if (sdkInt >= Build.VERSION_CODES.TIRAMISU) {
            isGranted(context, Manifest.permission.READ_MEDIA_IMAGES)
        } else {
            false
        }
        val hasVisualUserSelected = if (sdkInt >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            isGranted(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
        } else {
            false
        }
        val hasReadExternalStorage = if (sdkInt < Build.VERSION_CODES.TIRAMISU) {
            isGranted(context, Manifest.permission.READ_EXTERNAL_STORAGE)
        } else {
            false
        }

        return resolvePermissionState(
            sdkInt = sdkInt,
            hasReadMediaImages = hasReadMediaImages,
            hasReadVisualUserSelected = hasVisualUserSelected,
            hasReadExternalStorage = hasReadExternalStorage
        )
    }

    /**
     * Pure resolution logic separated for unit testing across Android SDK levels.
     */
    internal fun resolvePermissionState(
        sdkInt: Int,
        hasReadMediaImages: Boolean,
        hasReadVisualUserSelected: Boolean,
        hasReadExternalStorage: Boolean
    ): MediaPermissionState {
        return when {
            sdkInt >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> when {
                hasReadMediaImages -> MediaPermissionState.GRANTED_ALL
                hasReadVisualUserSelected -> MediaPermissionState.GRANTED_PARTIAL
                else -> MediaPermissionState.DENIED
            }
            sdkInt >= Build.VERSION_CODES.TIRAMISU -> {
                if (hasReadMediaImages) MediaPermissionState.GRANTED_ALL else MediaPermissionState.DENIED
            }
            else -> {
                if (hasReadExternalStorage) MediaPermissionState.GRANTED_ALL else MediaPermissionState.DENIED
            }
        }
    }

    fun requiredPermissionsForRequest(sdkInt: Int = Build.VERSION.SDK_INT): Array<String> {
        return when {
            sdkInt >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            )
            sdkInt >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES
            )
            else -> arrayOf(
                Manifest.permission.READ_EXTERNAL_STORAGE
            )
        }
    }

    fun createAppSettingsIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun needsLegacyWritePermissionForExport(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            !isGranted(context, Manifest.permission.WRITE_EXTERNAL_STORAGE)
    }

    private fun isGranted(context: Context, permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) ==
            PackageManager.PERMISSION_GRANTED
    }
}
