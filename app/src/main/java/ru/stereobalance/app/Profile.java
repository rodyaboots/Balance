package ru.stereobalance.app;

import java.util.Locale;
import java.util.Map;

/** Stored intentions are not permission to amplify audio on a new connection. */
final class Profile {
    int left=100,right=100;
    boolean boost,external,sessions;
    Profile copy() {
        Profile p=new Profile();
        p.left=left; p.right=right; p.boost=boost; p.external=external; p.sessions=sessions;
        return p;
    }
    // Manual OFF discards excess gain, as in 1.1. A declined/revoked session grant
    // must not use this method: it only limits effective() and leaves the profile intact.
    void disableBoost() {
        boost=false; left=Levels.allowed(left,false); right=Levels.allowed(right,false);
    }
    int effective(int side,boolean approved) {
        return Levels.allowed(side==0?left:right,boost && approved);
    }
    static String addressKey(String address) {
        if (address==null) return null;
        String s=address.trim().toUpperCase(Locale.ROOT);
        if (!s.matches("[0-9A-F]{2}(:[0-9A-F]{2}){5}") || s.equals("02:00:00:00:00:00")
                || s.equals("00:00:00:00:00:00") || s.equals("FF:FF:FF:FF:FF:FF")) return null;
        return "addr:"+s;
    }
    static String nameKey(String label) {
        // Length delimits the name, including slashes or other preference-key characters.
        return "name:"+label.length()+":"+label;
    }
    static int number(Map<String,?> data,String k) {
        Object v=data.get(k); return v instanceof Integer?Levels.limit((Integer)v):100;
    }
    static Profile load(Map<String,?> data,String key,String legacy,boolean oldMode) {
        Profile p=new Profile();
        if (Boolean.TRUE.equals(data.get(key+"/created"))) {
            p.left=number(data,key+"/0"); p.right=number(data,key+"/1");
            p.external=Boolean.TRUE.equals(data.get(key+"/other"));
            p.boost=Boolean.TRUE.equals(data.get(key+"/boost"));
            p.sessions=Boolean.TRUE.equals(data.get(key+"/sessions"));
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
