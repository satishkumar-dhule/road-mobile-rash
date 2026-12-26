package com.satishkumardhule.apexrash.ui.rash

import com.satishkumardhule.apexrash.R
import com.satishkumardhule.apexrash.rash.RashTrack
import com.satishkumardhule.apexrash.rash.RashWeather

/**
 * Shared biome-authentic skybox resolver so ALL 56 world circuits display matching daylight,
 * desert, alpine snow, coastal, monsoon, or night-metro photography across Track Select & Race.
 */
internal fun skyResForTrack(track: RashTrack): Int = when {
    track.index == 0 -> R.drawable.img_sky_manhattan
    track.index == 1 -> R.drawable.img_sky_canyon
    track.index == 2 -> R.drawable.img_sky_alpine
    track.index == 3 -> R.drawable.img_sky_metro
    track.index == 4 -> R.drawable.img_sky_mesa
    track.index == 5 -> R.drawable.img_sky_finals
    track.biome.isNight && track.isUrban -> R.drawable.img_sky_metro
    track.biome.isNight -> R.drawable.img_sky_finals
    track.biome.weather == RashWeather.SNOW -> R.drawable.img_sky_alpine
    track.isDesert && track.dirtAmount >= 0.72f -> R.drawable.img_sky_mesa
    track.isDesert -> R.drawable.img_sky_canyon
    track.isUrban -> R.drawable.img_sky_manhattan
    track.biome.weather == RashWeather.RAIN -> R.drawable.img_sky_finals
    track.biome.hasOceanLeft -> R.drawable.img_sky_coast
    else -> R.drawable.img_sky_alpine
}
