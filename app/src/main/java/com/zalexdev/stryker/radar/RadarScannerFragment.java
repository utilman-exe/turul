package com.zalexdev.stryker.radar;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;
import androidx.fragment.app.Fragment;

import com.zalexdev.stryker.R;
import com.zalexdev.stryker.utils.RadarView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * Full-screen proximity scanner. The same radar used on the Command Deck, promoted to
 * a standalone tool: a large RadarView plots every detection by signal strength
 * (stronger = nearer the centre) with a live, continuously refreshing list. Two modes,
 * Wi-Fi and Bluetooth LE, selected via the {@code mode} argument.
 */
public class RadarScannerFragment extends Fragment {

    public static final String ARG_MODE = "mode";
    public static final String MODE_WIFI = "wifi";
    public static final String MODE_BLE = "ble";

    private static final int REQ_PERMS = 7731;

    private String mode = MODE_WIFI;

    private RadarView radar;
    private LinearLayout list;
    private TextView status;

    private final Handler handler = new Handler(Looper.getMainLooper());

    // BLE
    private android.bluetooth.le.BluetoothLeScanner bleScanner;
    private android.bluetooth.le.ScanCallback bleCallback;
    private final LinkedHashMap<String, android.bluetooth.le.ScanResult> bleFound = new LinkedHashMap<>();

    private boolean scanning = false;

    public static RadarScannerFragment create(String mode) {
        RadarScannerFragment f = new RadarScannerFragment();
        Bundle b = new Bundle();
        b.putString(ARG_MODE, mode);
        f.setArguments(b);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        if (getArguments() != null) mode = getArguments().getString(ARG_MODE, MODE_WIFI);
        View v = inflater.inflate(R.layout.fragment_radar_scanner, container, false);
        radar = v.findViewById(R.id.radar_big);
        list = v.findViewById(R.id.radar_list);
        status = v.findViewById(R.id.radar_status);
        TextView title = v.findViewById(R.id.radar_title);
        TextView subtitle = v.findViewById(R.id.radar_subtitle);
        boolean ble = MODE_BLE.equals(mode);
        title.setText(ble ? "BLUETOOTH RADAR" : "SIGNAL RADAR");
        subtitle.setText(ble ? "Sweeping for nearby BLE devices…" : "Sweeping for nearby Wi-Fi networks…");
        return v;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (hasPermissions()) start();
        else requestPermissions(neededPermissions(), REQ_PERMS);
    }

    @Override
    public void onPause() {
        super.onPause();
        stop();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_PERMS) {
            if (hasPermissions()) start();
            else setStatus("permission denied", true);
        }
    }

    // ---- scanning lifecycle ----

    private void start() {
        if (scanning) return;
        scanning = true;
        if (MODE_BLE.equals(mode)) startBle();
        else handler.post(wifiTick);
    }

    private void stop() {
        scanning = false;
        handler.removeCallbacksAndMessages(null);
        stopBle();
    }

    // ---- Wi-Fi ----

    private final Runnable wifiTick = new Runnable() {
        @Override
        public void run() {
            if (!isAdded() || getContext() == null) return;
            List<android.net.wifi.ScanResult> results = null;
            try {
                android.net.wifi.WifiManager wm = (android.net.wifi.WifiManager)
                        requireContext().getApplicationContext().getSystemService(Context.WIFI_SERVICE);
                if (wm != null) {
                    try { wm.startScan(); } catch (Throwable ignored) {}
                    results = wm.getScanResults();
                }
            } catch (Throwable ignored) {}
            renderWifi(results);
            handler.postDelayed(this, 4000);
        }
    };

    private void renderWifi(@Nullable List<android.net.wifi.ScanResult> results) {
        if (!isAdded()) return;
        if (results == null || results.isEmpty()) {
            radar.clear();
            list.removeAllViews();
            list.addView(row("· no networks yet", R.color.hud_text_mute));
            setStatus("SCANNING…", false);
            return;
        }
        Collections.sort(results, (a, b) -> b.level - a.level);
        List<RadarView.Blip> blips = new ArrayList<>();
        int n = Math.min(results.size(), 18);
        int open = 0;
        for (int i = 0; i < n; i++) {
            android.net.wifi.ScanResult r = results.get(i);
            boolean op = isOpen(r);
            if (op) open++;
            String key = (r.BSSID != null && !r.BSSID.isEmpty()) ? r.BSSID : ("i" + i);
            blips.add(RadarView.Blip.fromSignal(r.level, -40, -90, key, op));
        }
        radar.setNetworks(blips);
        list.removeAllViews();
        for (android.net.wifi.ScanResult r : results) {
            String ssid = (r.SSID == null || r.SSID.isEmpty()) ? "<hidden>" : r.SSID;
            boolean op = isOpen(r);
            list.addView(row((op ? "● " : "· ") + pad(ssid) + "  " + r.level + "dBm"
                    + (op ? "  OPEN" : ""), op ? R.color.signal_crit
                    : (r.level > -67 ? R.color.hud_text : R.color.hud_text_dim)));
        }
        setStatus(results.size() + " NETWORKS · " + open + " OPEN", false);
    }

    private boolean isOpen(android.net.wifi.ScanResult r) {
        String c = r.capabilities == null ? "" : r.capabilities.toUpperCase();
        return !c.contains("WPA") && !c.contains("WEP") && !c.contains("RSN") && !c.contains("PSK");
    }

    // ---- Bluetooth LE ----

    private void startBle() {
        bleFound.clear();
        android.bluetooth.BluetoothManager bm = (android.bluetooth.BluetoothManager)
                requireContext().getSystemService(Context.BLUETOOTH_SERVICE);
        android.bluetooth.BluetoothAdapter ad = bm == null ? null : bm.getAdapter();
        if (ad == null || !ad.isEnabled()) { setStatus("bluetooth off", true); return; }
        bleScanner = ad.getBluetoothLeScanner();
        if (bleScanner == null) { setStatus("no BLE scanner", true); return; }
        bleCallback = new android.bluetooth.le.ScanCallback() {
            @Override
            public void onScanResult(int type, android.bluetooth.le.ScanResult r) {
                if (r != null && r.getDevice() != null) bleFound.put(r.getDevice().getAddress(), r);
            }
        };
        try { bleScanner.startScan(bleCallback); }
        catch (SecurityException e) { setStatus("permission denied", true); return; }
        handler.post(bleRefresh);
    }

    private void stopBle() {
        if (bleScanner != null && bleCallback != null) {
            try { bleScanner.stopScan(bleCallback); } catch (Throwable ignored) {}
        }
        bleCallback = null;
    }

    private final Runnable bleRefresh = new Runnable() {
        @Override
        public void run() {
            if (!isAdded()) return;
            renderBle(new ArrayList<>(bleFound.values()));
            handler.postDelayed(this, 2000);
        }
    };

    private void renderBle(List<android.bluetooth.le.ScanResult> results) {
        if (!isAdded()) return;
        if (results.isEmpty()) {
            radar.clear();
            list.removeAllViews();
            list.addView(row("· no devices yet", R.color.hud_text_mute));
            setStatus("SCANNING…", false);
            return;
        }
        Collections.sort(results, (a, b) -> b.getRssi() - a.getRssi());
        List<RadarView.Blip> blips = new ArrayList<>();
        int n = Math.min(results.size(), 18);
        for (int i = 0; i < n; i++) {
            android.bluetooth.le.ScanResult r = results.get(i);
            String key = (r.getDevice() != null && r.getDevice().getAddress() != null)
                    ? r.getDevice().getAddress() : ("b" + i);
            blips.add(RadarView.Blip.fromSignal(r.getRssi(), -45, -100, key, r.getRssi() > -55));
        }
        radar.setNetworks(blips);
        list.removeAllViews();
        for (android.bluetooth.le.ScanResult r : results) {
            String name = null;
            if (r.getScanRecord() != null) name = r.getScanRecord().getDeviceName();
            if (name == null || name.trim().isEmpty()) name = r.getDevice().getAddress();
            int rssi = r.getRssi();
            boolean strong = rssi > -55;
            list.addView(row((strong ? "● " : "· ") + pad(name) + "  " + rssi + "dBm",
                    strong ? R.color.signal_crit : (rssi > -75 ? R.color.hud_text : R.color.hud_text_dim)));
        }
        setStatus(results.size() + " DEVICES", false);
    }

    // ---- permissions ----

    private String[] neededPermissions() {
        List<String> p = new ArrayList<>();
        p.add(Manifest.permission.ACCESS_FINE_LOCATION);
        if (MODE_BLE.equals(mode) && Build.VERSION.SDK_INT >= 31) {
            p.add(Manifest.permission.BLUETOOTH_SCAN);
        }
        if (MODE_WIFI.equals(mode) && Build.VERSION.SDK_INT >= 33) {
            p.add(Manifest.permission.NEARBY_WIFI_DEVICES);
        }
        return p.toArray(new String[0]);
    }

    private boolean hasPermissions() {
        if (getContext() == null) return false;
        for (String perm : neededPermissions()) {
            if (ContextCompat.checkSelfPermission(requireContext(), perm)
                    != PackageManager.PERMISSION_GRANTED) return false;
        }
        return true;
    }

    // ---- helpers ----

    private void setStatus(String text, boolean warn) {
        if (status == null) return;
        status.setText(text);
        status.setTextColor(ContextCompat.getColor(requireContext(),
                warn ? R.color.signal_crit : R.color.hud_text_mute));
    }

    private String pad(String s) {
        if (s == null) return "";
        return s.length() > 22 ? s.substring(0, 21) + "…" : s;
    }

    private TextView row(String text, int colorRes) {
        TextView tv = new TextView(requireContext());
        tv.setText(text);
        tv.setTextColor(ContextCompat.getColor(requireContext(), colorRes));
        tv.setTextSize(12f);
        tv.setMaxLines(1);
        tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        try { tv.setTypeface(ResourcesCompat.getFont(requireContext(), R.font.hud_mono)); }
        catch (Throwable ignored) {}
        int pad = (int) (3 * getResources().getDisplayMetrics().density);
        tv.setPadding(0, pad, 0, pad);
        return tv;
    }
}
