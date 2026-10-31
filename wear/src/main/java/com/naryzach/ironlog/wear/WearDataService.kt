package com.naryzach.ironlog.wear

import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.WearableListenerService

/**
 * Background listener service for Wear OS data item changes from the phone.
 */
class WearDataService : WearableListenerService() {
    override fun onDataChanged(dataEvents: DataEventBuffer) {
        // DataClient listeners in active activities/ViewModels handle UI updates.
        // This service ensures Google Play Services wakes the wear process on data sync if needed.
    }
}
