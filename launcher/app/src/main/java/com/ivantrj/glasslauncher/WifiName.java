package com.ivantrj.glasslauncher;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Handler;

/** Follows the name of the network the TV is on. */
final class WifiName {

    interface Listener { void onName(String name); }

    private final WifiManager wifiManager;
    private final ConnectivityManager connectivity;
    private final ConnectivityManager.NetworkCallback callback;
    private final Listener listener;

    WifiName(Context context, Handler main, Listener listener) {
        this.listener = listener;
        wifiManager = context.getApplicationContext().getSystemService(WifiManager.class);
        connectivity = context.getSystemService(ConnectivityManager.class);
        callback = new ConnectivityManager.NetworkCallback() {
            @Override public void onAvailable(Network n) { main.post(WifiName.this::update); }
            @Override public void onLost(Network n) { main.post(WifiName.this::update); }
            @Override public void onCapabilitiesChanged(Network n, NetworkCapabilities c) { main.post(WifiName.this::update); }
        };
    }

    void start() {
        connectivity.registerDefaultNetworkCallback(callback);
        update();
    }

    void stop() { connectivity.unregisterNetworkCallback(callback); }

    private void update() {
        Network network = connectivity.getActiveNetwork();
        NetworkCapabilities caps = network == null ? null : connectivity.getNetworkCapabilities(network);
        String text;
        if (caps == null) {
            text = "Hors ligne";
        } else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) {
            text = "Ethernet";
        } else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
            text = ssid();
        } else {
            text = "Connecté";
        }
        listener.onName(text);
    }

    private String ssid() {
        WifiInfo info = wifiManager.getConnectionInfo();
        String ssid = info == null ? null : info.getSSID();
        if (ssid == null || ssid.equals(WifiManager.UNKNOWN_SSID) || ssid.isEmpty()) {
            return "Wi-Fi"; // name hidden: location permission or location mode is off
        }
        return ssid.startsWith("\"") && ssid.endsWith("\"") ? ssid.substring(1, ssid.length() - 1) : ssid;
    }
}
