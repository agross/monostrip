package de.therightstuff.monostrip

import android.content.Context
import android.content.res.Configuration

class ThemeActivity : Main() {
    companion object {
        var night = 0
    }

    override fun attachBaseContext(base: Context) {
        val config = Configuration(base.resources.configuration)
        config.uiMode = (config.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or night
        super.attachBaseContext(base.createConfigurationContext(config))
    }
}
