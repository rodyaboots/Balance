package ru.stereobalance.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.os.Build;

final class Output {
    static final AudioAttributes MEDIA = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
    final boolean bluetooth;
    final boolean available;
    final String name;
    final String key;
    final int deviceId;
    private Output(AudioDeviceInfo d, boolean available) {
        bluetooth = d != null;
        this.available = available;
        deviceId = bluetooth ? d.getId() : -1;
        String label = "";
        if (d != null) {
            try { label = d.getProductName().toString().trim(); } catch (RuntimeException ignored) {}
        }
        if (label.length() == 0 || label.equals(Build.MODEL)) label = "Bluetooth-аудио";
        name = label;
        key = bluetooth ? "bt:" + name : "preview";
    }

    String displayName(Context context) {
        if (!bluetooth) return context.getString(available ? R.string.choose_headphones : R.string.connect_headphones);
        return "Bluetooth-аудио".equals(name) ? context.getString(R.string.bt_default) : name;
    }

    static boolean isBt(AudioDeviceInfo d) {
        if (d == null || !d.isSink()) return false;
        switch (d.getType()) {
            case AudioDeviceInfo.TYPE_BLUETOOTH_A2DP:
            case AudioDeviceInfo.TYPE_BLE_HEADSET:
            case AudioDeviceInfo.TYPE_BLE_SPEAKER:
            case AudioDeviceInfo.TYPE_HEARING_AID: return true;
            default: return false;
        }
    }

    @SuppressWarnings("deprecation")
    static Output read(AudioManager am) {
        AudioDeviceInfo first = null;
        try {
            for (AudioDeviceInfo d : am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
                if (isBt(d) && first == null) first = d;
            }
            if (Build.VERSION.SDK_INT >= 33) {
                java.util.List<AudioDeviceInfo> route = am.getAudioDevicesForAttributes(MEDIA);
                if (!route.isEmpty()) {
                    // Don't apply a global effect to a mirror containing a non-Bluetooth sink.
                    for (AudioDeviceInfo d : route) if (!isBt(d)) return new Output(null, first != null);
                    return new Output(route.get(0), true);
                }
            }
            if (first != null && (first.getType() != AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
                    || am.isBluetoothA2dpOn())) return new Output(first, true);
        } catch (RuntimeException ignored) {}
        return new Output(null, first != null);
    }

    boolean same(Output other) {
        return other != null && deviceId == other.deviceId && key.equals(other.key) && available == other.available;
    }
    SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("channels",Context.MODE_PRIVATE);
    }
    int read(Context context, int side) {
        return Levels.limit(prefs(context).getInt(key + "/" + side, 100));
    }
    void save(Context context, int l, int r) {
        prefs(context).edit().putInt(key + "/0",l).putInt(key + "/1",r).apply();
    }
}
