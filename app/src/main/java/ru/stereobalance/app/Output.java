package ru.stereobalance.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Resources;
import android.media.AudioAttributes;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.media.MediaRouter;
import android.os.Build;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

final class Output {
    static final AudioAttributes MEDIA = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
    private static final String[] SYSTEM_ROUTE_LABELS={
            "default_audio_route_name", "default_audio_route_name_headphones",
            "default_audio_route_name_usb", "default_audio_route_name_dock_speakers",
            "default_audio_route_name_hdmi", "default_audio_route_name_external_device",
            "bluetooth_a2dp_audio_route_name"
    };
    final boolean headphones,bluetooth,wired,stableIdentity,available,temporary;
    final String name,key,legacy;
    final int deviceId;
    private final int kind;

    private Output(Context c,AudioDeviceInfo d,boolean available,AudioDeviceInfo[] all) {
        kind=deviceKind(d);
        headphones=kind!=Profile.LOCAL;
        bluetooth=kind==Profile.BT;
        wired=kind==Profile.ANALOG || kind==Profile.USB;
        this.available=available;
        deviceId=headphones?d.getId():-1;
        String label=headphones?productName(d):"";
        if (kind==Profile.ANALOG || genericSystemLabel(c,label)) label="";
        name=label;
        String rawAddress=bluetooth?address(d):null;
        String addressKey=Profile.addressKey(rawAddress);
        boolean uniqueName=!label.isEmpty(),uniqueAddress=addressKey!=null;
        if (headphones) for (AudioDeviceInfo other:all) {
            if (other.getId()==deviceId) continue;
            if (deviceKind(other)==kind &&
                    Profile.comparableLabel(productName(other)).equals(Profile.comparableLabel(label))) uniqueName=false;
            if (bluetooth && isBluetoothOutput(other) && addressKey!=null &&
                    addressKey.equals(Profile.addressKey(address(other)))) uniqueAddress=false;
        }
        stableIdentity=Profile.stableAddress(kind,rawAddress,uniqueAddress);
        key=Profile.routeKey(kind,rawAddress,label,uniqueName,deviceId);
        temporary=key.startsWith("temporary:");
        legacy=!headphones?"preview":bluetooth && uniqueName?"bt:"+label:null;
    }

    String displayName(Context context) {
        if (!headphones) return context.getString(available ? R.string.device_local_choose : R.string.device_local_connect);
        if (kind==Profile.ANALOG) return context.getString(R.string.device_analog);
        if (!name.isEmpty()) return name;
        return context.getString(bluetooth?R.string.bt_default:R.string.device_usb);
    }

    private static int deviceKind(AudioDeviceInfo d) {
        if (d==null || !d.isSink()) return Profile.LOCAL;
        switch (d.getType()) {
            case AudioDeviceInfo.TYPE_BLUETOOTH_A2DP:
            case AudioDeviceInfo.TYPE_BLE_HEADSET:
            case AudioDeviceInfo.TYPE_HEARING_AID: return Profile.BT;
            // Do not call explicitly identified speaker types headphones (A2DP does not
            // expose whether the physical receiver is a speaker or a pair of headphones).
            case AudioDeviceInfo.TYPE_WIRED_HEADSET:
            case AudioDeviceInfo.TYPE_WIRED_HEADPHONES: return Profile.ANALOG;
            case AudioDeviceInfo.TYPE_USB_HEADSET:
            case AudioDeviceInfo.TYPE_USB_DEVICE: return Profile.USB;
            default: return Profile.LOCAL;
        }
    }

    // SCO is a separate call path, not a competing media output for MEDIA attributes.
    private static boolean isBluetoothOutput(AudioDeviceInfo d) {
        if (d==null || !d.isSink()) return false;
        switch (d.getType()) {
            case AudioDeviceInfo.TYPE_BLUETOOTH_A2DP:
            case AudioDeviceInfo.TYPE_HEARING_AID:
            case AudioDeviceInfo.TYPE_BLE_HEADSET:
            case AudioDeviceInfo.TYPE_BLE_SPEAKER:
            case AudioDeviceInfo.TYPE_BLE_BROADCAST: return true;
            default: return false;
        }
    }
    private static boolean isWiredExternal(AudioDeviceInfo d) {
        if (d==null || !d.isSink()) return false;
        if (deviceKind(d)==Profile.ANALOG || deviceKind(d)==Profile.USB) return true;
        switch (d.getType()) {
            case AudioDeviceInfo.TYPE_USB_ACCESSORY:
            case AudioDeviceInfo.TYPE_LINE_ANALOG:
            case AudioDeviceInfo.TYPE_LINE_DIGITAL:
            case AudioDeviceInfo.TYPE_AUX_LINE:
            case AudioDeviceInfo.TYPE_DOCK:
            case AudioDeviceInfo.TYPE_HDMI:
            case AudioDeviceInfo.TYPE_HDMI_ARC:
            case AudioDeviceInfo.TYPE_HDMI_EARC:
            case AudioDeviceInfo.TYPE_BUS: return true;
            default: return false;
        }
    }
    static boolean isHeadphones(AudioDeviceInfo d) { return deviceKind(d)!=Profile.LOCAL; }
    static boolean isBt(AudioDeviceInfo d) { return deviceKind(d)==Profile.BT; }

    private static String productName(AudioDeviceInfo d) {
        try {
            CharSequence label=d.getProductName(); return label==null?"":label.toString().trim();
        } catch (RuntimeException ignored) { return ""; }
    }
    private static String address(AudioDeviceInfo d) {
        try { return d.getAddress(); } catch (RuntimeException ignored) { return null; }
    }

    // The pre-33 system MediaRouter may call its real default audio route "Headphones" or
    // "USB" after an AudioRoutesInfo mainType change. Match Android's own localized
    // resources, not the app's translated strings or merely the set of connected sinks.
    private static boolean resourceEquals(Resources res,String resource,String label) {
        if (res==null || label.isEmpty()) return false;
        try {
            int id=res.getIdentifier(resource,"string","android");
            return id!=0 && label.equals(Profile.comparableLabel(res.getString(id)));
        } catch (RuntimeException ignored) { return false; }
    }
    private static boolean systemLabel(Context c,String resource,String label) {
        String normalized=Profile.comparableLabel(label);
        return resourceEquals(Resources.getSystem(),resource,normalized) ||
                resourceEquals(c.getResources(),resource,normalized) ||
                (c.getApplicationContext()!=null && resourceEquals(c.getApplicationContext().getResources(),resource,normalized));
    }
    private static boolean genericSystemLabel(Context c,String label) {
        if (Profile.genericName(label,Build.MODEL)) return true;
        for (String resource:SYSTEM_ROUTE_LABELS) if (systemLabel(c,resource,label)) return true;
        return false;
    }

    private static AudioDeviceInfo uniqueNamed(Context c,AudioDeviceInfo[] all,String label,int kind) {
        if (genericSystemLabel(c,label)) return null;
        AudioDeviceInfo candidate=null;
        String wanted=Profile.comparableLabel(label);
        for (AudioDeviceInfo d:all) if (wanted.equals(Profile.comparableLabel(productName(d)))) {
            // A name shared with a built-in/non-headphone output or another endpoint
            // cannot prove that the selected route is this external device.
            if (candidate!=null || !isHeadphones(d) || (kind!=Profile.NAMED_EXTERNAL && deviceKind(d)!=kind)) return null;
            candidate=d;
        }
        return candidate;
    }
    private static AudioDeviceInfo legacyRoute(Context c,AudioDeviceInfo[] all) {
        MediaRouter router=(MediaRouter)c.getSystemService(Context.MEDIA_ROUTER_SERVICE);
        if (router==null) return null;
        MediaRouter.RouteInfo selected=router.getSelectedRoute(MediaRouter.ROUTE_TYPE_LIVE_AUDIO);
        MediaRouter.RouteInfo defaultRoute=router.getDefaultRoute();
        if (selected==null || defaultRoute==null) return null;
        CharSequence rawName=selected.getName();
        String routeName=rawName==null?"":rawName.toString().trim();
        int expected=Profile.legacyRouteKind(selected.getPlaybackType()==MediaRouter.RouteInfo.PLAYBACK_TYPE_LOCAL,
                selected.getCategory()==defaultRoute.getCategory(),selected==defaultRoute,
                selected.getDeviceType()==MediaRouter.RouteInfo.DEVICE_TYPE_BLUETOOTH,
                selected.getDeviceType()==MediaRouter.RouteInfo.DEVICE_TYPE_UNKNOWN,
                systemLabel(c,"default_audio_route_name_headphones",routeName),
                systemLabel(c,"default_audio_route_name_usb",routeName));
        if (expected==Profile.LOCAL) return null;
        if (expected==Profile.NAMED_EXTERNAL) return uniqueNamed(c,all,routeName,expected);
        AudioDeviceInfo candidate=null;
        int competitors=0;
        for (AudioDeviceInfo d:all) {
            if (expected==Profile.BT?isBluetoothOutput(d):isWiredExternal(d)) competitors++;
            if (deviceKind(d)==expected) candidate=d;
        }
        // The default route's label describes an aggregate of wired connections on
        // Android 9–12. A connected analog jack and USB/HDMI at the same time can
        // therefore not establish which actually receives the global mix.
        if (competitors==1) return candidate;
        // A typed Bluetooth route with multiple connected devices may still have an
        // unambiguous product name. A generic default wired route cannot distinguish them.
        return expected==Profile.BT && competitors>1?uniqueNamed(c,all,routeName,expected):null;
    }

    static Output read(Context c) {
        AudioManager am=c.getSystemService(AudioManager.class);
        AudioDeviceInfo[] all=new AudioDeviceInfo[0];
        boolean available=false;
        try {
            all=am.getDevices(AudioManager.GET_DEVICES_OUTPUTS);
            for (AudioDeviceInfo d:all) if (isHeadphones(d)) { available=true; break; }
            AudioDeviceInfo selected=null;
            if (Build.VERSION.SDK_INT>=33) {
                List<AudioDeviceInfo> route=am.getAudioDevicesForAttributes(MEDIA);
                // Empty, ambiguous, or mirrored routes are not safe places for a global effect.
                if (route.size()==1 && isHeadphones(route.get(0))) {
                    AudioDeviceInfo routed=route.get(0);
                    // The selected endpoint must still appear among live outputs; a stale
                    // route ID immediately after an unplug is not confirmation.
                    for (AudioDeviceInfo d:all) if (d.getId()==routed.getId() && d.getType()==routed.getType() && isHeadphones(d)) {
                        selected=d; break;
                    }
                }
            } else selected=legacyRoute(c,all);
            if (selected!=null) return new Output(c,selected,true,all);
        } catch (RuntimeException ignored) {}
        return new Output(c,null,available,all);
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
        return other!=null && deviceId==other.deviceId && key.equals(other.key) && available==other.available
                && kind==other.kind && stableIdentity==other.stableIdentity;
    }
    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("channels",Context.MODE_PRIVATE);
    }
    // A device with no stable identity or unambiguous product name uses only the
    // current connection. The shared analog profile is intentionally separate.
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
        } else if (headphones && (!Boolean.valueOf(stableIdentity).equals(data.get(key+"/stableIdentity"))
                || !kindLabel().equals(data.get(key+"/kind"))
                || (!name.isEmpty() && !name.equals(data.get(key+"/name"))))) {
            metadata(sp.edit()).apply();
        }
        return p;
    }
    private String kindLabel() {
        return bluetooth?"bt":kind==Profile.ANALOG?"analog":kind==Profile.USB?"usb":"local";
    }
    private SharedPreferences.Editor metadata(SharedPreferences.Editor e) {
        if (!headphones) return e;
        e.putString(key+"/kind",kindLabel()).putBoolean(key+"/stableIdentity",stableIdentity);
        if (!name.isEmpty()) e.putString(key+"/name",name);
        return e;
    }
    private SharedPreferences.Editor write(SharedPreferences.Editor e,Profile p) {
        return metadata(e.putBoolean(key+"/created",true).putInt(key+"/0",p.left).putInt(key+"/1",p.right).putInt(key+"/master",Levels.masterLimit(p.master))
                .putBoolean(key+"/boost",p.boost).putBoolean(key+"/other",p.external)
                .putBoolean(key+"/sessions",p.sessions).putBoolean(key+"/autoBoost",p.autoBoost && p.boost && stableIdentity));
    }
    void save(Context c,Profile p) {
        if (temporary) {temp=p.copy(); temp.autoBoost=false; tempId=deviceId;}
        else write(prefs(c).edit(),p).apply();
    }
    void setExternal(Context c,boolean value) {
        if (temporary) { if (temp!=null && tempId==deviceId) temp.external=value; }
        else prefs(c).edit().putBoolean(key+"/other",value).apply();
    }

    static final class StoredProfile {
        final String key,name;
        final Profile profile;
        final boolean bluetooth,wired,stableIdentity;
        StoredProfile(String key,String name,Profile profile,boolean bluetooth,boolean wired,boolean stableIdentity) {
            this.key=key; this.name=name; this.profile=profile; this.bluetooth=bluetooth; this.wired=wired;
            this.stableIdentity=stableIdentity;
        }
    }
    // Enumerate the original v1.2 rows as well as new rows. No profile migration
    // depends on a localized label, and no private data leaves the preferences.
    static List<StoredProfile> savedProfiles(Context c) {
        Map<String,?> data=prefs(c).getAll();
        List<StoredProfile> profiles=new ArrayList<>();
        for (Map.Entry<String,?> entry:data.entrySet()) {
            String pref=entry.getKey();
            if (!pref.endsWith("/created") || !Boolean.TRUE.equals(entry.getValue())) continue;
            String key=pref.substring(0,pref.length()-"/created".length());
            String oldName=Profile.keyName(key);
            boolean bt=Profile.isAddressKey(key) || oldName!=null;
            boolean analog=Profile.ANALOG_KEY.equals(key);
            String usbName=key.startsWith(Profile.USB_PREFIX)?Profile.keyName(key.substring(Profile.USB_PREFIX.length())):null;
            boolean wired=analog || usbName!=null;
            if (!bt && !wired) continue; // Local preview, legacy aliases and temporary IDs aren't headphone profiles.
            boolean stable=Profile.isAddressKey(key) && Boolean.TRUE.equals(data.get(key+"/stableIdentity"));
            Object metadata=data.get(key+"/name");
            String label=metadata instanceof String?(String)metadata:"";
            if (label.isEmpty()) label=oldName!=null?oldName:usbName!=null?usbName:"";
            if (analog) label=c.getString(R.string.device_analog);
            else if (label.isEmpty() || genericSystemLabel(c,label)) label=c.getString(bt?R.string.bt_default:R.string.device_usb);
            profiles.add(new StoredProfile(key,label,Profile.load(data,key,null,false),bt,wired,stable));
        }
        profiles.sort(Comparator.comparing((StoredProfile p)->p.name,String.CASE_INSENSITIVE_ORDER).thenComparing(p->p.key));
        return profiles;
    }
}
