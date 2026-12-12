package dev.mortal1.launcher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Android TV Settings looks for a receiver of com.tv.settings.action.PARTNER_CUSTOMIZATION and reads
 * named resources from its app to add entries (res/values/settings_partner.xml). This receiver only
 * marks the launcher as that app; it never does anything itself.
 */
public class SettingsPartner extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {}
}
