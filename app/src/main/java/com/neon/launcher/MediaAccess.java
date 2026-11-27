package com.neon.launcher;

import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

/**
 * Notification access: lets the music card see the playing song and lets the
 * launcher's notification panel list and dismiss notifications.
 * Nothing is saved or sent anywhere.
 */
public class MediaAccess extends NotificationListenerService {
    static MediaAccess connected;
    static Runnable onChange; // set by the launcher while it is in front

    @Override public void onListenerConnected() {
        connected = this;
        changed();
    }

    @Override public void onListenerDisconnected() {
        connected = null;
        changed();
    }

    @Override public void onNotificationPosted(StatusBarNotification n) { changed(); }

    @Override public void onNotificationRemoved(StatusBarNotification n) { changed(); }

    private void changed() {
        if (onChange != null) onChange.run(); // callbacks arrive on the main thread
    }
}
