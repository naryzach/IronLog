package com.naryzach.ironlog.wear

import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import com.naryzach.ironlog.IronLogApp

/**
 * Service that receives messages sent from the Wear OS companion watch to the phone.
 */
class WearListenerService : WearableListenerService() {
    override fun onMessageReceived(messageEvent: MessageEvent) {
        val app = application as? IronLogApp ?: return
        // queued, not launched: a tap on the watch must be applied in the order it was sent
        app.container.wearSync.enqueue(messageEvent.path, messageEvent.data)
    }
}
