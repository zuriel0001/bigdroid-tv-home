package com.gathin.tvhome;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** hotspot_stays_on: the regular look at the hotspot (HotspotKeeper), which also starts Home's process when it was closed. */
public class HotspotCheck extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (context.getResources().getBoolean(R.bool.hotspot_stays_on)) HotspotKeeper.keep(context);
    }
}
