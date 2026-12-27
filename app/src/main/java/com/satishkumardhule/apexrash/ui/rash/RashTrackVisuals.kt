package com.satishkumardhule.apexrash.ui.rash

import com.satishkumardhule.apexrash.R
import com.satishkumardhule.apexrash.rash.RashTrack
import com.satishkumardhule.apexrash.rash.RashWeather

/**
 * Shared biome-authentic skybox resolver so ALL 56 world circuits display matching daylight,
 * desert, alpine snow, coastal, monsoon, or night-metro photography across Track Select & Race.
 */
internal fun skyResForTrack(track: RashTrack): Int = when {
    track.biome.weather == RashWeather.SNOW -> R.drawable.img_sky_alpine
    track.biome.isNight && track.isUrban -> R.drawable.img_sky_metro
    track.biome.isNight -> R.drawable.img_sky_finals
    track.isDesert && track.dirtAmount >= 0.72f -> R.drawable.img_sky_mesa
    track.isDesert -> R.drawable.img_sky_canyon
    track.biome.hasOceanLeft -> R.drawable.img_sky_coast
    track.isUrban && track.biome.weather == RashWeather.RAIN -> R.drawable.img_sky_finals
    track.isUrban -> R.drawable.img_sky_manhattan
    track.biome.weather == RashWeather.RAIN -> R.drawable.img_sky_finals
    else -> R.drawable.img_sky_alpine
}
