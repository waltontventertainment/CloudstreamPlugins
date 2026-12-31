package com.waltontventertainment.vidbox

import android.content.Context
import com.lagradost.cloudstream3.plugins.CloudstreamPlugin
import com.lagradost.cloudstream3.plugins.Plugin

@CloudstreamPlugin
class VidboxPlugin : Plugin() {
    override fun load(context: Context) {
        registerMainAPI(VidboxProvider())
    }
}
