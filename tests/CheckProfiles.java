package ru.stereobalance.app;

import java.util.HashMap;
import java.util.Map;

/** Host-JVM regression cases for profile identity, legacy import, and the fresh-grant boundary. */
public final class CheckProfiles {
    private static void check(boolean ok,String message) { if (!ok) throw new AssertionError(message); }
    private static Profile load(Map<String,Object> rows,String key,String legacy) {
        return Profile.load(rows,key,legacy,true);
    }
    public static void main(String[] args) {
        String a=Profile.addressKey("12:34:56:78:9a:bc"),b=Profile.addressKey("12:34:56:78:9a:bd");
        check(a.equals(Profile.addressKey("12:34:56:78:9A:BC")) && !a.equals(b),"two addresses, same label");
        for (String masked:new String[]{null,"","  ","00:00:00:00:00:00","02:00:00:00:00:00","ff:ff:ff:ff:ff:ff","default"})
            check(Profile.addressKey(masked)==null,"masked/invalid address");
        check(!Profile.nameKey("Ear/0").equals(Profile.nameKey("Ear")+"/0"),"name delimiters");
        Map<String,Object> prefs=new HashMap<>();
        String old="bt:Ear/headset";
        prefs.put(old+"/0",230); prefs.put(old+"/1",64);
        Profile legacy=load(prefs,a,old);
        check(legacy.left==230 && legacy.right==64 && legacy.sessions && !legacy.external && !legacy.boost,"1.1 migration");
        check(legacy.effective(0,false)==100 && legacy.effective(1,false)==64,"safe 1.1 import");
        prefs.put("claimed:"+old,a); // Original 1.1 rows have not been erased.
        Profile other=load(prefs,b,old);
        check(other.left==100 && other.right==100 && !other.external && !other.sessions,"don't clone a claimed legacy profile");
        prefs.put(a+"/created",true); prefs.put(a+"/0",230); prefs.put(a+"/1",64);
        prefs.put(a+"/boost",true); prefs.put(a+"/other",true); prefs.put(a+"/sessions",true);
        Profile reopened=load(prefs,a,old);
        check(reopened.boost && reopened.external && reopened.sessions,"switches and mode restore");
        check(reopened.effective(0,false)==100 && reopened.left==230 && reopened.boost,"decline never discards stored gain");
        check(reopened.effective(0,true)==230 && reopened.effective(1,true)==64,"approved gain");
        reopened.disableBoost();
        check(!reopened.boost && reopened.effective(0,true)==100 && reopened.left==100 && reopened.right==64,"manual OFF caps stored gain, unlike cancel");
        prefs.put(a+"/other",false);
        Profile afterStop=load(prefs,a,old);
        check(!afterStop.external && afterStop.boost && afterStop.left==230,"Stop only changes the external switch");
        check(!load(prefs,b,old).external && !load(prefs,b,old).boost,"two same-named pairs isolated");
        prefs.put(a+"/0",-300); prefs.put(a+"/1",301);
        check(load(prefs,a,old).left==0 && load(prefs,a,old).right==300,"bounded saved levels");
        check(load(prefs,"preview-v2","preview").left==100,"speaker preview is independent");
        System.out.println("Profile identities, masked addresses, independent toggles, migration, Stop and safe consent passed.");
    }
}
