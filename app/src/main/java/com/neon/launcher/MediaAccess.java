package com.neon.launcher;

import android.service.notification.NotificationListenerService;

/**
 * Android only reveals the playing song to apps with notification access.
 * This service is intentionally empty: no notification is read or stored.
 */
public class MediaAccess extends NotificationListenerService {}
