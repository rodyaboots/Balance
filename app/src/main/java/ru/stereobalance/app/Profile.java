package ru.stereobalance.app;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Map;

/** Stored intentions are not permission to amplify audio on an unidentified connection. */
final class Profile {
    // These are our route classes, not Android platform device-type constants.
    static final int LOCAL=0, BT=1, ANALOG=2, USB=3, NAMED_EXTERNAL=4;
    static final String PREVIEW_KEY="preview-v2", ANALOG_KEY="wired:analog";
    static final String USB_PREFIX="wired:usb:";
    int left=100,right=100,master=100;
    boolean boost,external,sessions,autoBoost;
    Profile copy() {
        Profile p=new Profile();
        p.left=left; p.right=right; p.master=master; p.boost=boost; p.external=external; p.sessions=sessions; p.autoBoost=autoBoost;
        return p;
    }
    // Explicit OFF discards excess gain and its standing approval. A declined/revoked
    // session grant must not use this method: it only limits effective().
    void disableBoost() {
        boost=false; autoBoost=false; left=Levels.allowed(left,false); right=Levels.allowed(right,false);
        master=Levels.masterAllowed(master,false);
    }
    int effective(int side,boolean approved) {
        return Levels.combined(left,right,master,side,boost && approved);
    }
    static String addressKey(String address) {
        if (address==null) return null;
        String s=address.trim().toUpperCase(Locale.ROOT);
        if (!s.matches("[0-9A-F]{2}(:[0-9A-F]{2}){5}") || s.equals("02:00:00:00:00:00")
                || s.equals("00:00:00:00:00:00") || s.equals("FF:FF:FF:FF:FF:FF")) return null;
        return "addr:"+s;
    }
    static boolean isAddressKey(String key) {
        return key!=null && key.startsWith("addr:") && key.equals(addressKey(key.substring(5)));
    }
    static String nameKey(String label) {
        // Keep v1.2's exact, length-delimited key; never derive it from a translated UI label.
        return "name:"+label.length()+":"+label;
    }
    static String keyName(String key) {
        if (key==null || !key.startsWith("name:")) return null;
        int split=key.indexOf(':',5);
        if (split<0) return null;
        String label=key.substring(split+1);
        return !label.isEmpty() && key.equals(nameKey(label))?label:null;
    }
    static String comparableLabel(String label) {
        return label==null?"":Normalizer.normalize(label.trim(),Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT).replace('‐','-').replace('‑','-').replace('–','-').replace('—','-');
    }
    static boolean genericName(String label,String model) {
        String s=comparableLabel(label);
        // Reject common translated/default product labels before deriving a persistent name key.
        if (s.isEmpty() || s.equals(comparableLabel(model))) return true;
        switch (s) {
            case "bluetooth": case "bluetooth audio": case "bluetooth-audio": case "bluetooth-аудио":
            case "bluetooth headphones": case "bluetooth headset": case "bluetooth earphones":
            case "bluetooth device": case "bluetooth speaker":
            case "наушники bluetooth": case "bluetooth-наушники": case "bluetooth наушники":
            case "гарнитура bluetooth": case "bluetooth-гарнитура": case "bluetooth-устройство":
            case "устройство bluetooth": case "динамик bluetooth":
            case "headphone": case "headphones": case "headset": case "earphones": case "wired headphones":
            case "wired headset": case "wired audio": case "наушники": case "гарнитура":
            case "проводные наушники": case "проводная гарнитура": case "проводное аудио":
            case "usb": case "usb device": case "usb audio": case "usb headset": case "usb headphones":
            case "usb-устройство": case "usb-аудио": case "usb-наушники": case "usb-гарнитура":
            case "speaker": case "phone speaker": case "this device": case "this phone": case "phone":
            case "unknown": case "default": case "динамик": case "динамик телефона":
            case "это устройство": case "это телефон": case "телефон": case "неизвестно":
                return true;
            default: return false;
        }
    }
    static String routeKey(int kind,String address,String label,boolean uniqueName,int portId) {
        if (kind==LOCAL) return PREVIEW_KEY;
        if (kind==ANALOG) return ANALOG_KEY; // The analog jack cannot identify the connected pair.
        if (kind==BT && addressKey(address)!=null) return addressKey(address);
        boolean named=uniqueName && label!=null && !label.isEmpty();
        if (kind==BT && named) return nameKey(label);
        if (kind==USB && named) return USB_PREFIX+nameKey(label);
        return "temporary:"+portId;
    }
    static boolean stableAddress(int kind,String address,boolean uniqueAddress) {
        return kind==BT && uniqueAddress && addressKey(address)!=null;
    }
    // A selected legacy system route must be local and independently identified;
    // a connected headset alone does not establish media routing.
    static int legacyRouteKind(boolean local,boolean system,boolean isDefault,boolean btType,
                                boolean unknownType,boolean analogLabel,boolean usbLabel) {
        if (!local || !system) return LOCAL;
        if (!isDefault && btType) return BT;
        if (!unknownType) return LOCAL;
        if (isDefault) return analogLabel!=usbLabel?(analogLabel?ANALOG:USB):LOCAL;
        return NAMED_EXTERNAL;
    }
    static int number(Map<String,?> data,String k) {
        Object v=data.get(k); return v instanceof Integer?Levels.limit((Integer)v):100;
    }
    static int masterNumber(Map<String,?> data,String k) {
        Object v=data.get(k); return v instanceof Integer?Levels.masterLimit((Integer)v):Levels.UNITY;
    }
    static Profile load(Map<String,?> data,String key,String legacy,boolean oldMode) {
        Profile p=new Profile();
        if (Boolean.TRUE.equals(data.get(key+"/created"))) {
            p.left=number(data,key+"/0"); p.right=number(data,key+"/1");
            p.master=masterNumber(data,key+"/master");
            p.external=Boolean.TRUE.equals(data.get(key+"/other"));
            p.boost=Boolean.TRUE.equals(data.get(key+"/boost"));
            p.sessions=Boolean.TRUE.equals(data.get(key+"/sessions"));
            // Never interpret a non-address/ambiguous identity as saved boost permission.
            p.autoBoost=isAddressKey(key) && p.boost && Boolean.TRUE.equals(data.get(key+"/autoBoost"));
        } else if (canMigrate(data,legacy)) {
            p.sessions=oldMode;
            p.left=number(data,legacy+"/0"); p.right=number(data,legacy+"/1");
            // 1.1 didn't save any switch. Existing high levels remain available by explicit consent.
        }
        return p;
    }
    static boolean canMigrate(Map<String,?> data,String legacy) {
        return legacy!=null && !data.containsKey("claimed:"+legacy) &&
                (data.containsKey(legacy+"/0") || data.containsKey(legacy+"/1"));
    }
}
