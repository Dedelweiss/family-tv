package com.ivantrj.glasslauncher;

import android.service.notification.NotificationListenerService;

/**
 * Empty on purpose. Android lets an app read the active media sessions (what Spotify is
 * playing) only when it is an enabled notification listener; NowPlaying uses that grant.
 * It reads no notification. Enabled once over ADB:
 * cmd notification allow_listener com.ivantrj.glasslauncher/com.ivantrj.glasslauncher.MediaListener
 */
public class MediaListener extends NotificationListenerService {
}
