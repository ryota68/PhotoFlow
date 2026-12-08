package com.photoflow.organizer.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class PhotoFlowDestinationsTest {

    @Test
    fun organizeRoute_withoutStartPhotoId_returnsBaseRoute() {
        assertEquals("organize", PhotoFlowRoute.Organize.createRoute())
    }

    @Test
    fun organizeRoute_withStartPhotoId_includesQueryParameter() {
        assertEquals("organize?startPhotoId=42", PhotoFlowRoute.Organize.createRoute(42L))
    }
}
