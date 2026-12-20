package com.akynex.logicmix.feature.mechanical.light

import android.content.Context
import com.akynex.logicmix.domain.mechanical.light.GemLibrary

/** Loads the supplied `gem_models.json` once from the app assets. */
internal object LightAssets {
    @Volatile private var cached: GemLibrary? = null

    fun library(context: Context): GemLibrary = cached ?: synchronized(this) {
        cached ?: context.applicationContext.assets.open("light_path/gem_models.json").bufferedReader().use { GemLibrary.parse(it.readText()) }.also { cached = it }
    }
}
