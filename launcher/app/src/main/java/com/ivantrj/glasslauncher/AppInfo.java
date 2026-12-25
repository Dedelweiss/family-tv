package com.ivantrj.glasslauncher;

import android.content.Intent;

/** One application as a block: its name in full, the name written on the block, its colour, and how to open it. */
final class AppInfo {
    final String packageName, label, name;
    final int color;
    final Intent launchIntent;

    AppInfo(String packageName, String label, String name, int color, Intent launchIntent) {
        this.packageName = packageName;
        this.label = label;
        this.name = name;
        this.color = color;
        this.launchIntent = launchIntent;
    }
}
