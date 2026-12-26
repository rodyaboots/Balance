package ru.stereobalance.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.media.MediaRouter;
import android.os.Build;
import java.util.Map;

final class Output {
    static final AudioAttributes MEDIA = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
    final boolean bluetooth,available,temporary;
    final String name,key,legacy;
    final int deviceId;

    private Output(AudioDeviceInfo d,boolean available,boolean uniqueName) {
        bluetooth=d!=null; this.available=available;
        deviceId=bluetooth?d.getId():-1;
        String label="",address=null;
        if (d!=null) {
            try { label=d.getProductName().toString().trim(); } catch (RuntimeException ignored) {}
            try { address=Profile.addressKey(d.getAddress()); } catch (RuntimeException ignored) {}
        }
        if (label.equals(Build.MODEL) || label.equalsIgnoreCase("Bluetooth") ||
            label.equalsIgnoreCase("Bluetooth audio") || label.equalsIgnoreCase("Bluetooth-аудио")) label="";
        name=label;
        boolean named=uniqueName && !label.isEmpty();
        key=!bluetooth?"preview-v2":address!=null?address:named?Profile.nameKey(label):"temporary:"+deviceId;
        temporary=bluetooth && address==null && !named;
        legacy=!bluetooth?"preview":named?"bt:"+label:null;
    }
    String displayName(Context context) {
        if (!bluetooth) return context.getString(available ? R.string.choose_headphones : R.string.connect_headphones);
        return name.isEmpty()?context.getString(R.string.bt_default):name;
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

    static Output read(Context c) {
        AudioManager am=c.getSystemService(AudioManager.class);
        int count=0;
        try {
            AudioDeviceInfo[] all=am.getDevices(AudioManager.GET_DEVICES_OUTPUTS);
            AudioDeviceInfo selected=null;
            for (AudioDeviceInfo d:all) if (isBt(d)) { selected=d; count++; }
            if (Build.VERSION.SDK_INT>=33) {
                java.util.List<AudioDeviceInfo> route=am.getAudioDevicesForAttributes(MEDIA);
                // Empty, ambiguous, or mirrored routes are not safe places for a global effect.
                selected=route.size()==1 && isBt(route.get(0))?route.get(0):null;
            } else {
                // Enumeration (including isBluetoothA2dpOn on some devices) only tells us
                // what is connected. Require an independently confirmed selected media route.
                MediaRouter router=(MediaRouter)c.getSystemService(Context.MEDIA_ROUTER_SERVICE);
                MediaRouter.RouteInfo route=router==null?null:router.getSelectedRoute(MediaRouter.ROUTE_TYPE_LIVE_AUDIO);
                boolean verified=count==1 && route!=null && route.getDeviceType()==MediaRouter.RouteInfo.DEVICE_TYPE_BLUETOOTH;
                if (!verified && count==1 && route!=null && route!=router.getDefaultRoute() &&
                        route.getPlaybackType()==MediaRouter.RouteInfo.PLAYBACK_TYPE_LOCAL &&
                        route.getDeviceType()==MediaRouter.RouteInfo.DEVICE_TYPE_UNKNOWN) {
                    String label=String.valueOf(selected.getProductName()).trim();
                    verified=!label.isEmpty() && !label.equals(Build.MODEL) && label.equals(String.valueOf(route.getName()).trim());
                }
                if (!verified) selected=null;
            }
            if (selected!=null) {
                boolean unique=true;
                for (AudioDeviceInfo d:all) if (isBt(d) && d.getId()!=selected.getId() &&
                        String.valueOf(d.getProductName()).trim().equals(String.valueOf(selected.getProductName()).trim())) unique=false;
                return new Output(selected,true,unique);
            }
        } catch (RuntimeException ignored) {}
        return new Output(null,count>0,false);
    }

    /** Passive route selections also catch a change between two still-connected outputs. */
    static final class Watch extends MediaRouter.SimpleCallback {
        private final Runnable changed;
        private MediaRouter router;
        Watch(Context c,Runnable changed) {
            this.changed=changed;
            try {
                router=(MediaRouter)c.getSystemService(Context.MEDIA_ROUTER_SERVICE);
                if (router!=null) router.addCallback(MediaRouter.ROUTE_TYPE_LIVE_AUDIO,this,0);
            } catch (RuntimeException ignored) { router=null; } // Device callback and polling remain.
        }
        @Override public void onRouteSelected(MediaRouter r,int type,MediaRouter.RouteInfo info) { changed.run(); }
        @Override public void onRouteUnselected(MediaRouter r,int type,MediaRouter.RouteInfo info) { changed.run(); }
        @Override public void onRouteChanged(MediaRouter r,MediaRouter.RouteInfo info) { changed.run(); }
        void close() {
            if (router!=null) { try { router.removeCallback(this); } catch (RuntimeException ignored) {} router=null; }
        }
    }

    boolean same(Output other) {
        return other!=null && deviceId==other.deviceId && key.equals(other.key) && available==other.available;
    }
    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("channels",Context.MODE_PRIVATE);
    }
    // A device with neither an address nor an unambiguous product name must not inherit
    // someone else's settings after reconnect/process restart. Keep just the current connection.
    private static int tempId=-1;
    private static Profile temp;
    static void forgetTemporary() { temp=null;tempId=-1; }
    Profile load(Context c) {
        if (temporary) {
            if (temp==null || tempId!=deviceId) { temp=new Profile(); tempId=deviceId; }
            return temp.copy();
        }
        SharedPreferences sp=prefs(c);
        Map<String,?> data=sp.getAll();
        boolean oldMode=c.getSharedPreferences("ui",Context.MODE_PRIVATE).getBoolean("sessions",false);
        Profile p=Profile.load(data,key,legacy,oldMode);
        if (!Boolean.TRUE.equals(data.get(key+"/created"))) {
            SharedPreferences.Editor e=sp.edit();
            if (Profile.canMigrate(data,legacy)) e.putString("claimed:"+legacy,key);
            write(e,p).apply();
        }
        return p;
    }
    private SharedPreferences.Editor write(SharedPreferences.Editor e,Profile p) {
        return e.putBoolean(key+"/created",true).putInt(key+"/0",p.left).putInt(key+"/1",p.right)
                .putBoolean(key+"/boost",p.boost).putBoolean(key+"/other",p.external)
                .putBoolean(key+"/sessions",p.sessions);
    }
    void save(Context c,Profile p) {
        if (temporary) {temp=p.copy(); tempId=deviceId;}
        else write(prefs(c).edit(),p).apply();
    }
    void setExternal(Context c,boolean value) {
        if (temporary) { if (temp!=null && tempId==deviceId) temp.external=value; }
        else prefs(c).edit().putBoolean(key+"/other",value).apply();
    }
}
