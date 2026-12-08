package com.photoflow.organizer.data.media

import android.os.Build
import org.junit.Assert.assertEquals
import org.junit.Test

class MediaPermissionHelperTest {

    @Test
    fun android8To12_usesReadExternalStorage() {
        assertEquals(
            MediaPermissionState.GRANTED_ALL,
            MediaPermissionHelper.resolvePermissionState(
                sdkInt = Build.VERSION_CODES.Q,
                hasReadMediaImages = false,
                hasReadVisualUserSelected = false,
                hasReadExternalStorage = true
            )
        )
        assertEquals(
            MediaPermissionState.DENIED,
            MediaPermissionHelper.resolvePermissionState(
                sdkInt = Build.VERSION_CODES.O,
                hasReadMediaImages = false,
                hasReadVisualUserSelected = false,
                hasReadExternalStorage = false
            )
        )
    }

    @Test
    fun android13_usesReadMediaImages() {
        assertEquals(
            MediaPermissionState.GRANTED_ALL,
            MediaPermissionHelper.resolvePermissionState(
                sdkInt = Build.VERSION_CODES.TIRAMISU,
                hasReadMediaImages = true,
                hasReadVisualUserSelected = false,
                hasReadExternalStorage = false
            )
        )
        assertEquals(
            MediaPermissionState.DENIED,
            MediaPermissionHelper.resolvePermissionState(
                sdkInt = Build.VERSION_CODES.TIRAMISU,
                hasReadMediaImages = false,
                hasReadVisualUserSelected = false,
                hasReadExternalStorage = true
            )
        )
    }

    @Test
    fun android14Plus_supportsFullPartialAndDeniedStates() {
        assertEquals(
            MediaPermissionState.GRANTED_ALL,
            MediaPermissionHelper.resolvePermissionState(
                sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
                hasReadMediaImages = true,
                hasReadVisualUserSelected = true,
                hasReadExternalStorage = false
            )
        )
        assertEquals(
            MediaPermissionState.GRANTED_PARTIAL,
            MediaPermissionHelper.resolvePermissionState(
                sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
                hasReadMediaImages = false,
                hasReadVisualUserSelected = true,
                hasReadExternalStorage = false
            )
        )
        assertEquals(
            MediaPermissionState.DENIED,
            MediaPermissionHelper.resolvePermissionState(
                sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
                hasReadMediaImages = false,
                hasReadVisualUserSelected = false,
                hasReadExternalStorage = false
            )
        )
    }
}
