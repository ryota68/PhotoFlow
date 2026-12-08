package com.photoflow.organizer

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.photoflow.organizer.utils.ImageLoaderConfig
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class PhotoFlowApp : Application(), ImageLoaderFactory {

    override fun newImageLoader(): ImageLoader {
        return ImageLoaderConfig.create(this)
    }
}
