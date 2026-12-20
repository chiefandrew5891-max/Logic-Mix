package com.akynex.logicmix.feature.mechanical.light

import android.content.Context
import com.akynex.logicmix.domain.mechanical.light.DeviceModel
import com.akynex.logicmix.domain.mechanical.light.EmeraldModel
import com.akynex.logicmix.domain.mechanical.light.GemLibrary
import com.akynex.logicmix.domain.mechanical.light.OpticalDevices

/** Loads the supplied `gem_models.json` once from the app assets. */
internal object LightAssets {
    @Volatile private var cached: GemLibrary? = null
    @Volatile private var cachedIsland: EmeraldModel? = null
    @Volatile private var cachedDevices: OpticalDevices? = null

    fun library(context: Context): GemLibrary = cached ?: synchronized(this) {
        devices(context)
        cached ?: context.applicationContext.assets.open("light_path/gem_models.json").bufferedReader().use { GemLibrary.parse(it.readText()) }.also { cached = it }
    }

    /** The supplied Sunstar emitter and Aether Orb receiver models. */
    fun devices(context: Context): OpticalDevices = cachedDevices ?: synchronized(this) {
        cachedDevices ?: context.applicationContext.assets.let { a ->
            fun load(name: String) = a.open("light_path/$name").bufferedReader().use { DeviceModel.parse(it.readText()) }
            OpticalDevices(load("sunstar_emitter.json"), load("aether_receiver.json"))
        }.also { cachedDevices = it }
    }

    /** The supplied Emerald Island terrain and stone modules. */
    fun island(context: Context): EmeraldModel = cachedIsland ?: synchronized(this) {
        cachedIsland ?: context.applicationContext.assets.open("light_path/emerald_island.json").bufferedReader().use { EmeraldModel.parse(it.readText()) }.also { cachedIsland = it }
    }
}
