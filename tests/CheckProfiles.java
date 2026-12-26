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
        check("Ear/0".equals(Profile.keyName(Profile.nameKey("Ear/0"))) && Profile.keyName("name:1:Ear/0")==null,
                "catalog safely parses old length-delimited keys");
        check(a.equals(Profile.routeKey(Profile.BT,"12:34:56:78:9a:bc","English headset name",true,11)) &&
                a.equals(Profile.routeKey(Profile.BT,"12:34:56:78:9A:BC","Имя гарнитуры",true,19)),
                "stable Bluetooth profile ignores locale, display name and port");
        check(Profile.stableAddress(Profile.BT,"12:34:56:78:9a:bc",true) &&
                !Profile.stableAddress(Profile.BT,"12:34:56:78:9a:bc",false) &&
                !Profile.stableAddress(Profile.BT,"02:00:00:00:00:00",true) &&
                !Profile.stableAddress(Profile.USB,"12:34:56:78:9a:bc",true),
                "only unambiguous valid Bluetooth address can restore boost");
        check(Profile.genericName("Bluetooth‑аудио","Model") && Profile.genericName("Headphones","Model") &&
                Profile.genericName("Наушники","Model") && Profile.genericName("Model","Model") &&
                !Profile.genericName("Earbrand Model 7","Model"),"generic localized names do not identify a pair");
        check(Profile.nameKey("Ear/0").equals(Profile.routeKey(Profile.BT,null,"Ear/0",true,42)) &&
                "temporary:42".equals(Profile.routeKey(Profile.BT,null,"Ear/0",false,42)) &&
                "temporary:42".equals(Profile.routeKey(Profile.BT,null,"",true,42)),"safe Bluetooth fallback");
        check(Profile.ANALOG_KEY.equals(Profile.routeKey(Profile.ANALOG,null,"Wired headphones",true,7)) &&
                Profile.ANALOG_KEY.equals(Profile.routeKey(Profile.ANALOG,null,"Проводные наушники",false,18)) &&
                !Profile.ANALOG_KEY.equals(Profile.PREVIEW_KEY),"shared analog jack is locale and port independent");
        String usb=Profile.routeKey(Profile.USB,"card=1;device=0","DAC/brand",true,6);
        check((Profile.USB_PREFIX+Profile.nameKey("DAC/brand")).equals(usb) &&
                usb.equals(Profile.routeKey(Profile.USB,"card=5;device=0","DAC/brand",true,81)) &&
                "temporary:6".equals(Profile.routeKey(Profile.USB,null,"",false,6)),
                "USB address is not a stable pair identity; unidentifiable USB uses session");
        check(Profile.PREVIEW_KEY.equals(Profile.routeKey(Profile.LOCAL,null,"Speaker",true,6)),
                "speaker is always independent preview");
        check(Profile.legacyRouteKind(true,true,true,false,true,true,false)==Profile.ANALOG &&
                Profile.legacyRouteKind(true,true,true,false,true,false,true)==Profile.USB &&
                Profile.legacyRouteKind(true,true,false,true,false,false,false)==Profile.BT,
                "selected legacy system routes identify headphone kind");
        check(Profile.legacyRouteKind(true,true,true,false,true,false,false)==Profile.LOCAL &&
                Profile.legacyRouteKind(true,true,true,false,true,true,true)==Profile.LOCAL &&
                Profile.legacyRouteKind(true,true,true,false,false,true,false)==Profile.LOCAL &&
                Profile.legacyRouteKind(false,true,true,false,true,true,false)==Profile.LOCAL &&
                Profile.legacyRouteKind(true,false,false,true,false,false,false)==Profile.LOCAL &&
                Profile.legacyRouteKind(true,true,false,false,true,false,false)==Profile.NAMED_EXTERNAL,
                "unknown, speaker, remote, ambiguous or non-system routes do not establish headphones");

        Map<String,Object> prefs=new HashMap<>();
        String old="bt:Ear/headset";
        prefs.put(old+"/0",230); prefs.put(old+"/1",64);
        check(new Profile().master==100,"new profile uses neutral master");
        Profile legacy=load(prefs,a,old);
        check(legacy.left==230 && legacy.right==64 && legacy.master==100 && legacy.sessions && !legacy.external && !legacy.boost,"1.1 migration");
        check(legacy.effective(0,false)==100 && legacy.effective(1,false)==64,"safe 1.1 import");
        prefs.put("claimed:"+old,a); // Original 1.1 rows have not been erased.
        Profile other=load(prefs,b,old);
        check(other.left==100 && other.right==100 && other.master==100 && !other.external && !other.sessions,"don't clone a claimed legacy profile");
        prefs.put(a+"/created",true); prefs.put(a+"/0",230); prefs.put(a+"/1",64);
        prefs.put(a+"/boost",true); prefs.put(a+"/other",true); prefs.put(a+"/sessions",true);
        Profile reopened=load(prefs,a,old);
        check(reopened.boost && reopened.external && reopened.sessions && reopened.master==100 && !reopened.autoBoost,"1.2 switches and mode restore without new grant");
        prefs.put(a+"/autoBoost",true);
        reopened=load(prefs,a,old);
        check(reopened.autoBoost && reopened.copy().autoBoost,"explicit standing grant persists and copies");
        check(reopened.effective(0,false)==100,"stored opt in alone is not session approval");
        String named=Profile.nameKey("Ear/headset");
        for (String key:new String[]{named,Profile.ANALOG_KEY,usb,Profile.PREVIEW_KEY,"temporary:7"}) {
            prefs.put(key+"/created",true); prefs.put(key+"/boost",true); prefs.put(key+"/autoBoost",true);
            prefs.put(key+"/0",230); prefs.put(key+"/1",58); prefs.put(key+"/other",true);
            Profile fallback=load(prefs,key,null);
            check(!fallback.autoBoost && fallback.left==230 && fallback.right==58 && fallback.external &&
                    fallback.effective(0,false)==100,"fallback stores levels/preferences but cannot grant auto boost: "+key);
        }
        check(reopened.effective(0,false)==100 && reopened.left==230 && reopened.boost,"decline never discards stored gain");
        check(reopened.effective(0,true)==230 && reopened.effective(1,true)==64,"approved gain");
        reopened.disableBoost();
        check(!reopened.boost && !reopened.autoBoost && reopened.effective(0,true)==100 && reopened.left==100 && reopened.right==64,"manual OFF caps stored gain, unlike cancel");
        prefs.put(a+"/other",false);
        Profile afterStop=load(prefs,a,old);
        check(!afterStop.external && afterStop.boost && afterStop.autoBoost && afterStop.left==230,"Stop only changes the external switch");

        // A 1.2.1 profile has no master row; missing or wrong-type fields never
        // turn a normal balance into an attenuated or amplified one on upgrade.
        prefs.put(a+"/master","not an integer");
        check(load(prefs,a,old).master==100,"malformed master is neutral");
        prefs.put(a+"/master",Integer.MIN_VALUE);
        check(load(prefs,a,old).master==50,"corrupt low master clamps to minimum");
        prefs.put(a+"/master",Integer.MAX_VALUE);
        check(load(prefs,a,old).master==300,"corrupt high master clamps to maximum");
        prefs.put(a+"/master",200);
        Profile withMaster=load(prefs,a,old);
        check(withMaster.master==200 && withMaster.copy().master==200,"master persisted and copied with profile");
        check(withMaster.effective(0,false)==100 && withMaster.effective(1,false)==64,
                "saved master above unity is capped without consent and target is retained");
        check(withMaster.master==200 && withMaster.left==230 && withMaster.right==64,
                "restriction does not overwrite the saved master or channels");
        check(withMaster.effective(0,true)==300 && withMaster.effective(1,true)==73,
                "approved master uses common headroom and original balance");
        withMaster.disableBoost();
        check(!withMaster.boost && !withMaster.autoBoost && withMaster.master==100 &&
                withMaster.left==100 && withMaster.right==64,"manual OFF caps stored master and both channels");

        prefs.put(a+"/master",50);
        prefs.put(a+"/0",100); prefs.put(a+"/1",50); prefs.put(a+"/boost",false);
        Profile quiet=load(prefs,a,old);
        check(quiet.master==50 && quiet.effective(0,false)==71 && quiet.effective(1,false)==35 &&
                quiet.effective(0,true)==71 && quiet.effective(1,true)==35,
                "attenuation works with or without a grant; disabled boost cannot be approved");
        quiet.disableBoost();
        check(quiet.master==50,"manual OFF preserves attenuated master");
        check(!load(prefs,b,old).external && !load(prefs,b,old).boost && load(prefs,b,old).master==100,"two same-named pairs isolated");
        prefs.put(Profile.ANALOG_KEY+"/master",79);
        prefs.put(Profile.PREVIEW_KEY+"/master",90);
        prefs.put(named+"/master",250);
        check(load(prefs,Profile.ANALOG_KEY,null).master==79 &&
                load(prefs,Profile.PREVIEW_KEY,"preview").master==90 &&
                load(prefs,named,null).master==250 && load(prefs,usb,null).master==100,
                "master is independent across analog, Bluetooth, USB, and local preview profiles");
        prefs.put(a+"/0",-300); prefs.put(a+"/1",301);
        check(load(prefs,a,old).left==0 && load(prefs,a,old).right==300,"bounded saved levels");
        check(load(prefs,Profile.PREVIEW_KEY,"preview").right==58 && load(prefs,a,old).right==300,"speaker preview is independent");
        System.out.println("Profile identities, locale-independent names, analog/USB and route fallback, migration, standing grant, Stop, per-profile master and safe consent passed.");
    }
}
