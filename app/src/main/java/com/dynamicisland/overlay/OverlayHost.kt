package com.dynamicisland.overlay

/** Process-wide handle so system receivers and the settings UI can talk to the running controller. */
object OverlayHost {
    @Volatile
    var controller: OverlayController? = null

    val connected: Boolean get() = controller != null

    fun setScreenOn(on: Boolean) {
        controller?.screenOn?.value = on
    }
}
