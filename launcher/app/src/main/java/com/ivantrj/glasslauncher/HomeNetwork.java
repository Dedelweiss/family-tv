package com.ivantrj.glasslauncher;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;

import java.net.Inet4Address;
import java.net.InetAddress;

/** The stick's own address on the home Wi-Fi: the only one the phone pages listen on. */
final class HomeNetwork {

    static InetAddress address(Context context) {
        ConnectivityManager cm = context.getSystemService(ConnectivityManager.class);
        LinkProperties lp = cm == null ? null : cm.getLinkProperties(cm.getActiveNetwork());
        if (lp == null) return null;
        for (LinkAddress la : lp.getLinkAddresses()) {
            if (la.getAddress() instanceof Inet4Address && la.getAddress().isSiteLocalAddress()) return la.getAddress();
        }
        return null;
    }

    private HomeNetwork() {}
}
