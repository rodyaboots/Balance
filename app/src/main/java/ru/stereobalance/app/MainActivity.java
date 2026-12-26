package ru.stereobalance.app;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.provider.*;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.util.Locale;
import static ru.stereobalance.app.Ui.*;

public final class MainActivity extends Activity {
    private static final int PICK=8, NOTIFY=9;
    final Handler handler=new Handler(Looper.getMainLooper());
    final int[] level={100,100};
    private final TextView[] values=new TextView[2], tests=new TextView[3];
    private final SeekBar[] controls=new SeekBar[2];
    private final int[] colors={GREEN,PURPLE};
    private String[] names;
    private Switch boostSwitch;
    private TextView boostDetail;
    private boolean approved, attempted, initialStart=true;
    private RouteCarry carry;
    private Profile profile;
    private AlertDialog boostDialog;
    private Output suppressed, waiting;
    private final TextView[] gainLabels=new TextView[2];
    private Ui u;
    private AudioManager audio;
    private Output device;
    private Output.Watch selection;
    private LocalPlayer player;
    private SharedPreferences settings;
    private TextView outputTitle, outputDetail, info, modeLink, fileText, playFile, times;
    private SeekBar timeline, masterControl;
    private TextView masterValue, masterTarget;
    private Output masterDragRoute;
    private boolean masterDragging;
    private int masterProposal=-1, masterDragStart=100;
    private Ui.Icon btIcon;
    private LinearLayout playerRow;
    private Switch enabled;
    private boolean visible, started, seekTouch, watched, noisyRegistered, firstDeviceSnapshot;
    private Uri uri;
    private String fileName;
    private final BroadcastReceiver noisy=new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (AudioManager.ACTION_AUDIO_BECOMING_NOISY.equals(intent.getAction())) suspendRoute();
        }
    };
    private final AudioDeviceCallback routes=new AudioDeviceCallback() {
        @Override public void onAudioDevicesAdded(AudioDeviceInfo[] d) {
            // The first callback enumerates devices already present, and does not
            // prove that a stale port has been re-added since a noisy/remove event.
            boolean added=!firstDeviceSnapshot;
            firstDeviceSnapshot=false;
            if (added && suppressed!=null) for (AudioDeviceInfo item:d) if (item.getId()==suppressed.deviceId) {
                suppressed=null; device=null; break;
            }
            refreshRoute();
        }
        @Override public void onAudioDevicesRemoved(AudioDeviceInfo[] d) {
            if (device!=null && device.headphones) for (AudioDeviceInfo item:d) if (item.getId()==device.deviceId) {
                suspendRoute(); break;
            }
            refreshRoute();
        }
    };
    private final Runnable poll=new Runnable() {
        @Override public void run() {
            if (!visible) return;
            refreshRoute();
            restoreOtherApps();
            handler.postDelayed(this,1600);
        }
    };

    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(Language.localized(base));
    }
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        u=new Ui(this);
        names=new String[]{getString(R.string.left),getString(R.string.right),getString(R.string.both)};
        BalanceService.translateNotification();
        settings=getSharedPreferences("ui",MODE_PRIVATE);
        audio=getSystemService(AudioManager.class);
        player=new LocalPlayer(this,audio);
        if (state!=null) {
            String s=state.getString("uri");
            if (s!=null) { uri=Uri.parse(s); fileName=state.getString("fileName",getString(R.string.file)); }
        }
        Object retained=getLastNonConfigurationInstance();
        if (retained instanceof RouteCarry) carry=(RouteCarry)retained;
        build();
        refreshRoute();
        playState();
    }
    @Override public Object onRetainNonConfigurationInstance() { return carry; }
    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (uri!=null) {
            out.putString("uri",uri.toString());
            out.putString("fileName",fileName);
        }
    }
    @Override protected void onStart() {
        super.onStart();
        started=true;
        // Re-read persisted settings even if the route has the same ID. Only a live
        // RouteCarry from an actual config change can transfer a temporary grant.
        Output current=Output.read(this);
        if (device!=null && !device.same(current)) player.stop();
        if (!initialStart && device!=null && device.temporary &&
                (!device.same(current) || (!BalanceService.runningFor(current) && !BalanceService.startingFor(current))))
            Output.forgetTemporary();
        if (!initialStart) approved=false;
        initialStart=false;
        device=null;
        if (!current.same(suppressed)) suppressed=null;
        BalanceService.listener=this::serviceChanged;
        firstDeviceSnapshot=true;
        try { audio.registerAudioDeviceCallback(routes,handler); watched=true; }
        catch (RuntimeException ignored) {}
        selection=new Output.Watch(this,this::refreshRoute);
        IntentFilter f=new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY);
        try {
            if (Build.VERSION.SDK_INT>=33) registerReceiver(noisy,f,Context.RECEIVER_NOT_EXPORTED);
            else registerReceiver(noisy,f);
            noisyRegistered=true;
        } catch (RuntimeException ignored) {}
        refreshRoute();
        if (carry!=null) { carry.close(); carry=null; }
        serviceChanged();
    }
    @Override protected void onResume() {
        super.onResume();
        visible=true;
        poll.run();
        if (waiting!=null) launchService();
    }
    @Override protected void onPause() {
        visible=false;
        handler.removeCallbacks(poll);
        super.onPause();
    }
    @Override protected void onStop() {
        started=false;
        // Register the bridge before removing the old activity callbacks. On an
        // ordinary stop no temporary grant or unnamed route is carried forward.
        if (carry!=null) carry.close();
        carry=isChangingConfigurations() && device!=null && device.headphones
                ? new RouteCarry(this,device,approved,suppressed!=null) : null;
        BalanceService.relockPending();
        if (selection!=null) { selection.close(); selection=null; }
        if (watched) { audio.unregisterAudioDeviceCallback(routes); watched=false; }
        if (noisyRegistered) { unregisterReceiver(noisy); noisyRegistered=false; }
        BalanceService.listener=null;
        if (device!=null && device.temporary && (carry==null || !carry.matches(device)) &&
                !BalanceService.runningFor(device) && !BalanceService.startingFor(device)) Output.forgetTemporary();
        closeBoostDialog();
        player.pause();
        handler.removeCallbacks(tick);
        super.onStop();
    }
    @Override protected void onDestroy() {
        player.stop();
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    @SuppressWarnings("deprecation")
    private void build() {
        FrameLayout page=new FrameLayout(this);
        page.setBackgroundColor(PAPER);
        if (Build.VERSION.SDK_INT>=30) {
            getWindow().setDecorFitsSystemWindows(false);
            page.setOnApplyWindowInsetsListener((v,i) -> {
                android.graphics.Insets b=i.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(b.left,b.top,b.right,b.bottom);
                return i;
            });
        }
        ScrollView scroll=new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        int screenWidth=getResources().getConfiguration().screenWidthDp;
        int margin=screenWidth < 350 ? 12 : 18;
        LinearLayout root=u.box(false);
        root.setPadding(u.dp(margin),u.dp(13),u.dp(margin),u.dp(26));
        scroll.addView(root,new ScrollView.LayoutParams(MATCH,WRAP));
        page.addView(scroll,new FrameLayout.LayoutParams(screenWidth>560?u.dp(560):MATCH,MATCH,Gravity.CENTER_HORIZONTAL));
        setContentView(page);

        LinearLayout top=u.put(root,u.box(true),MATCH,WRAP,0,0);
        u.put(top,u.icon("wave",GREEN,28),31,44,0,0);
        TextView title=u.put(top,u.text(getString(R.string.app_name),29,TEXT,true),0,WRAP,9,0);
        title.setLetterSpacing(-.028f);
        title.setAccessibilityHeading(true);
        TextView lang=u.put(top,u.button(getString(R.string.lang_code)+"  ▾",
                13,BLUE,0xff192436,14,v->chooseLanguage()),62,WRAP,4,0);
        lang.setMinHeight(u.dp(40));
        lang.setContentDescription("Язык / Language");
        u.put(top,u.iconButton("help",getString(R.string.help),MUTED,0x00000000,v->help()),44,44,0,0);

        LinearLayout bt=u.put(root,u.box(true),MATCH,WRAP,0,12);
        bt.setPadding(u.dp(13),u.dp(11),u.dp(13),u.dp(11));
        u.action(bt,0xff192436,20,v->{ refreshRoute(); DeviceProfiles.show(this,device, ()->openSettings(Settings.ACTION_BLUETOOTH_SETTINGS)); });
        btIcon=u.put(bt,u.icon("bt",BLUE,23),40,40,0,0);
        btIcon.setBackground(u.shape(0xff233858,14));
        LinearLayout metadata=u.put(bt,u.box(false),0,WRAP,12,0);
        outputTitle=u.put(metadata,u.text("",16,TEXT,true),MATCH,WRAP,0,0);
        outputTitle.setSingleLine(true);
        outputTitle.setEllipsize(TextUtils.TruncateAt.END);
        outputDetail=u.put(metadata,u.text("",13,BLUE,false),MATCH,WRAP,0,3);
        u.put(bt,u.icon("right",BLUE,18),22,26,3,0);

        LinearLayout masterCard=u.card(root,14);
        LinearLayout masterHeader=u.put(masterCard,u.box(true),MATCH,WRAP,0,0);
        TextView masterTitle=u.put(masterHeader,u.text(getString(R.string.master_volume),18,TEXT,true),0,WRAP,0,0);
        masterTitle.setAccessibilityHeading(true);
        masterValue=u.put(masterHeader,u.text("100%",25,BLUE,true),WRAP,WRAP,8,0);
        masterValue.setLetterSpacing(-.02f);
        masterValue.setFontFeatureSettings("tnum");
        LinearLayout masterRow=u.put(masterCard,u.box(true),MATCH,WRAP,0,6);
        u.put(masterRow,u.iconButton("minus",getString(R.string.master_decrease),TEXT,TILE,
                v->setMaster(profile.master-1)),42,42,0,0);
        masterControl=u.put(masterRow,u.slider(BLUE,getString(R.string.master_volume)),0,46,0,0);
        masterControl.setMax(Levels.MAX);
        masterControl.setMin(Levels.MASTER_MIN);
        masterControl.setKeyProgressIncrement(1);
        masterControl.setSaveEnabled(false);
        masterControl.setOnSeekBarChangeListener(new SliderChange() {
            @Override public void onStartTrackingTouch(SeekBar bar) {
                refreshRoute();
                masterDragging=true; masterDragRoute=device; masterProposal=-1; masterDragStart=profile.master;
            }
            @Override public void onProgressChanged(SeekBar bar,int x,boolean fromUser) {
                if (!fromUser || profile==null) return;
                Output previous=device; refreshRoute();
                if (previous!=device || suppressed!=null ||
                        (masterDragging && masterDragRoute!=device)) { paintValues(); return; }
                if (masterDragging && !profile.boost && x>100) {
                    // Show the requested target but don't persist or apply it before
                    // the explicit warning is accepted. Prompt only after release.
                    masterProposal=x;
                    masterValue.setText(x+"%");
                    masterTarget.setText(R.string.master_pending);
                    return;
                }
                masterProposal=-1;
                setMaster(x);
            }
            @Override public void onStopTrackingTouch(SeekBar bar) {
                int proposal=masterProposal;
                Output route=masterDragRoute;
                masterDragging=false; masterDragRoute=null; masterProposal=-1;
                refreshRoute();
                if (proposal>100 && route==device && suppressed==null) {
                    // Safe intermediate changes were audible while dragging. Restore
                    // the starting value before the prompt so Cancel keeps it intact.
                    if (!profile.boost && profile.master!=masterDragStart) {
                        profile.master=masterDragStart; apply();
                    }
                    setMaster(proposal);
                } else paintValues();
            }
        });
        u.put(masterRow,u.iconButton("plus",getString(R.string.master_increase),TEXT,TILE,
                v->setMaster(profile.master+1)),42,42,0,0);
        u.put(masterCard,u.text(getString(R.string.master_help),13,MUTED,false),MATCH,WRAP,0,3);
        masterTarget=u.put(masterCard,u.text("",13,BLUE,false),MATCH,WRAP,0,6);

        LinearLayout channelCard=u.card(root,14);
        for (int i=0;i<2;i++) {
            final int side=i;
            LinearLayout labels=u.put(channelCard,u.box(true),MATCH,WRAP,0,i==0?0:13);
            u.put(labels,u.icon(i==0?"L":"R",colors[i],24),26,32,0,0);
            TextView name=u.put(labels,u.text(names[i],18,TEXT,true),0,WRAP,6,0);
            gainLabels[i]=u.put(labels,u.text("",12,GOLD,false),WRAP,WRAP,2,0);
            values[i]=u.put(labels,u.text("100%",25,colors[i],true),WRAP,WRAP,3,0);
            values[i].setPadding(u.dp(4),0,0,0);
            values[i].setLetterSpacing(-.02f);
            values[i].setFontFeatureSettings("tnum");
            name.setAccessibilityHeading(true);
            LinearLayout row=u.put(channelCard,u.box(true),MATCH,WRAP,0,6);
            u.put(row,u.iconButton("minus",getString(R.string.decrease,names[i]),TEXT,TILE,
                    v->set(side,savedLevel(side)-1)),42,42,0,0);
            controls[i]=u.put(row,u.slider(colors[i],getString(R.string.earphone,names[i])),0,46,0,0);
            controls[i].setSaveEnabled(false);
            controls[i].setOnSeekBarChangeListener(new SliderChange() {
                @Override public void onProgressChanged(SeekBar bar,int x,boolean fromUser) {
                    if (fromUser) set(side,x);
                }
            });
            u.put(row,u.iconButton("plus",getString(R.string.increase,names[i]),TEXT,TILE,
                    v->set(side,savedLevel(side)+1)),42,42,0,0);
            if (i==0) u.line(channelCard,12);
        }
        u.line(channelCard,11);
        LinearLayout boostRow=u.put(channelCard,u.box(true),MATCH,WRAP,0,7);
        boostRow.setMinimumHeight(u.dp(42));
        u.put(boostRow,u.text(getString(R.string.boost),15,TEXT,true),0,WRAP,0,0);
        boostSwitch=u.put(boostRow,new Switch(this),WRAP,WRAP,6,0);
        boostSwitch.setContentDescription(getString(R.string.boost));
        boostSwitch.setSaveEnabled(false);
        boostSwitch.setOnClickListener(v->toggleBoost());
        boostRow.setOnClickListener(v->boostSwitch.performClick());
        boostDetail=u.put(channelCard,u.text("",13,GOLD,false),MATCH,WRAP,0,2);
        LinearLayout tools=u.put(root,u.box(true),MATCH,WRAP,0,8);
        TextView testHeading=u.put(tools,u.text(getString(R.string.test),17,TEXT,true),0,WRAP,3,0);
        testHeading.setAccessibilityHeading(true);
        TextView reset=u.put(tools,u.button(getString(R.string.reset),14,MUTED,0x00000000,15,v->reset()),WRAP,WRAP,2,0);
        reset.setContentDescription(getString(R.string.reset_desc));
        LinearLayout group=u.put(root,u.box(true),MATCH,WRAP,0,0);
        for (int side:new int[]{0,2,1}) {
            final int s=side;
            tests[side]=u.put(group,u.button("",14,TEXT,TILE,15,v->play(s)),0,WRAP,side==0?0:7,0);
        }
        LinearLayout effect=u.card(root,17);
        LinearLayout header=u.put(effect,u.box(true),MATCH,WRAP,0,0);
        u.put(header,u.text(getString(R.string.other_apps),17,TEXT,true),0,WRAP,0,0);
        enabled=u.put(header,new Switch(this),WRAP,WRAP,8,0);
        enabled.setMinHeight(u.dp(36));
        enabled.setContentDescription(getString(R.string.correction));
        enabled.setShowText(false);
        enabled.setSaveEnabled(false);
        enabled.setOnClickListener(v->toggle());
        header.setOnClickListener(v->enabled.performClick());
        info=u.put(effect,u.text("",14,MUTED,false),MATCH,WRAP,0,4);
        info.setLineSpacing(0,1.14f);
        modeLink=u.put(effect,u.button("",14,GREEN,0x00000000,12,v->chooseMode()),MATCH,WRAP,0,3);
        modeLink.setPadding(0,u.dp(8),0,u.dp(4));
        modeLink.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
        modeLink.setMinHeight(u.dp(40));

        LinearLayout fileCard=u.card(root,13);
        LinearLayout choose=u.put(fileCard,u.box(true),MATCH,WRAP,0,0);
        choose.setMinimumHeight(u.dp(44));
        u.action(choose,0x00000000,12,v->pick());
        u.put(choose,u.icon("folder",PURPLE,23),32,38,0,0);
        fileText=u.put(choose,u.text("",16,TEXT,true),0,WRAP,10,0);
        fileText.setMaxLines(2);
        fileText.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        fileText.setSingleLine(true);
        u.put(choose,u.icon("right",MUTED,18),21,25,3,0);
        playerRow=u.put(fileCard,u.box(false),MATCH,WRAP,0,6);
        timeline=u.put(playerRow,u.slider(PURPLE,getString(R.string.position)),MATCH,42,0,0);
        timeline.setOnSeekBarChangeListener(new SliderChange(){
            @Override public void onStartTrackingTouch(SeekBar bar) { seekTouch=true; }
            @Override public void onStopTrackingTouch(SeekBar bar) { seekTouch=false; player.seek(bar.getProgress()); }
            @Override public void onProgressChanged(SeekBar bar,int value,boolean fromUser) {
                if (fromUser && !seekTouch) player.seek(value);
            }
        });
        LinearLayout bottom=u.put(playerRow,u.box(true),MATCH,WRAP,0,0);
        playFile=u.put(bottom,u.button(getString(R.string.play_file),14,PAPER,PURPLE,15,v->play(LocalPlayer.FILE)),0,WRAP,0,0);
        times=u.put(bottom,u.text("",13,MUTED,false),WRAP,WRAP,14,0);
        u.put(root,u.button(getString(R.string.balance_link),14,BLUE,0x00000000,14,v->systemBalance()),MATCH,WRAP,0,10);
    }
    private static class SliderChange implements SeekBar.OnSeekBarChangeListener {
        @Override public void onStartTrackingTouch(SeekBar bar) {}
        @Override public void onStopTrackingTouch(SeekBar bar) {}
        @Override public void onProgressChanged(SeekBar bar,int x,boolean fromUser) {}
    }

    private void closeBoostDialog() {
        if (boostDialog!=null) { boostDialog.dismiss(); boostDialog=null; }
    }
    private void suspendRoute() {
        if (device==null) return;
        suppressed=device; waiting=null; attempted=true; approved=false; masterProposal=-1;
        closeBoostDialog(); player.stop();
        BalanceService.stop();
        if (carry!=null) { carry.close(); carry=null; }
        if (device.temporary) Output.forgetTemporary();
        updateLevels(); paintValues(); serviceState();
    }
    private void refreshRoute() {
        Output current=Output.read(this);
        boolean continuous=carry!=null && carry.matches(current);
        if (carry!=null && carry.suppressed(current)) {
            suppressed=current;
            approved=false; attempted=true; waiting=null;
            if (BalanceService.runningFor(current) || BalanceService.startingFor(current)) BalanceService.stop();
        }
        if (current.same(device)) {
            if (suppressed!=null) { updateLevels(); paintValues(); serviceState(); }
            return;
        }
        closeBoostDialog();
        masterProposal=-1;
        Output previous=device;
        if (previous!=null) {
            player.stop();
            if (previous.temporary) Output.forgetTemporary();
        }
        // An existing effect or a queued start may outlive its activity.
        if (!BalanceService.runningFor(current) && !BalanceService.startingFor(current)) BalanceService.stop();
        if (!current.same(suppressed)) suppressed=null;
        if (!current.same(waiting)) waiting=null;
        device=current; approved=false; attempted=false;
        // Keep a lost-route marker until startup finishes, even when its lease has
        // already detached. It also guards against a stale read in the new Activity.
        if (carry!=null && !continuous) carry.close();
        profile=device.load(this);
        approved=device.headphones && profile.boost && suppressed==null &&
                ((continuous && carry.approved) || autoBoostAllowed());
        BalanceService.message=0;
        outputTitle.setText(device.displayName(this));
        outputDetail.setText(device.headphones ? getString(device.temporary?R.string.session_profile:
                (device.wired?R.string.autosave_wired:R.string.autosave)) :
                getString(device.available?R.string.media_output:R.string.open_profiles));
        btIcon.tint(device.headphones?GREEN:BLUE);
        updateLevels();
        BalanceService.change(device,level[0],level[1],boostApproved());
        if (BalanceService.runningFor(device) && !profile.external) BalanceService.stop();
        paintValues(); serviceState(); restoreOtherApps();
    }
    private boolean autoBoostAllowed() {
        return device.headphones && device.stableIdentity && profile.boost && profile.autoBoost;
    }
    private int savedLevel(int side) { return side==0?profile.left:profile.right; }
    private boolean boostApproved() {
        return approved && profile!=null && profile.boost && device!=null && device.headphones && suppressed==null;
    }
    private int signalPercent(int percent) { return Math.round(100f*Levels.linear(percent)); }
    private void updateLevels() {
        level[0]=profile.effective(0,boostApproved());
        level[1]=profile.effective(1,boostApproved());
    }
    private void restoreOtherApps() {
        if (started && visible && device!=null && device.headphones && profile.external && !attempted
                && suppressed==null && waiting==null) {
            attempted=true;
            if (!BalanceService.runningFor(device) && !BalanceService.startingFor(device)) {
                waiting=device; launchService();
            }
        }
    }
    private void chooseLanguage() {
        int current=java.util.Arrays.asList(Language.TAGS).indexOf(Language.selected(this));
        new AlertDialog.Builder(this).setTitle("Язык / Language")
                .setSingleChoiceItems(new String[]{getString(R.string.automatic),"Русский","English"},
                        Math.max(0,current),(d,w)->{
                            d.dismiss();
                            if (w!=current) {
                                player.pause();
                                Language.select(this,w);
                            }
                        }).setNegativeButton(R.string.close,null).show();
    }
    private void toggleBoost() {
        Output previous=device; refreshRoute();
        if (device!=previous) return;
        boostSwitch.setChecked(profile.boost);
        if (profile.boost) {
            profile.disableBoost(); approved=false; apply(); return;
        }
        boostSwitch.setChecked(false);
        confirmBoost();
    }
    private void confirmBoost() { confirmBoost(-1); }
    private void confirmBoost(int proposedMaster) {
        if (boostDialog!=null) return;
        if (suppressed!=null) { note(getString(R.string.route_blocked)); return; }
        Output old=device; refreshRoute();
        if (device!=old || suppressed!=null) return;
        if (!device.headphones) { note(getString(R.string.need_headset)); return; }
        final Output previous=device;
        String warning=getString(R.string.boost_warn);
        Profile proposed=profile.copy();
        proposed.boost=true;
        if (proposedMaster>=Levels.MASTER_MIN) proposed.master=Levels.masterLimit(proposedMaster);
        if (proposed.master>100 || proposed.left>100 || proposed.right>100)
            warning+="\n\n"+getString(R.string.boost_restore_master,proposed.master,
                    signalPercent(proposed.effective(0,true)),signalPercent(proposed.effective(1,true)));
        final CheckBox remember=new CheckBox(this);
        remember.setText(R.string.auto_boost_consent);
        remember.setChecked(autoBoostAllowed());
        remember.setPadding(u.dp(4),u.dp(12),u.dp(4),u.dp(6));
        AlertDialog.Builder builder=new AlertDialog.Builder(this).setTitle(R.string.boost_title)
                .setMessage(warning+(device.stableIdentity?"":"\n\n"+getString(R.string.auto_boost_unavailable)))
                .setNegativeButton(R.string.cancel,null)
                .setPositiveButton(R.string.boost_enable,(d,w)->{
                    refreshRoute();
                    if (device!=previous || suppressed!=null || !visible) return;
                    profile.boost=true; approved=true;
                    if (proposedMaster>=Levels.MASTER_MIN) profile.master=Levels.masterLimit(proposedMaster);
                    profile.autoBoost=device.stableIdentity && remember.isChecked();
                    apply();
                });
        if (device.stableIdentity) {
            LinearLayout consent=u.box(false);
            consent.setPadding(u.dp(20),0,u.dp(20),u.dp(12));
            consent.addView(remember,new LinearLayout.LayoutParams(MATCH,WRAP));
            builder.setView(consent);
        }
        boostDialog=builder.create();
        boostDialog.setOnDismissListener(d->{ if(d==boostDialog) boostDialog=null; });
        boostDialog.show();
    }
    private void setMaster(int value) {
        Output previous=device; refreshRoute();
        if (device!=previous || suppressed!=null || (masterDragging && masterDragRoute!=device)) {
            paintValues(); return;
        }
        value=Levels.masterLimit(value);
        if (!profile.boost && value>100) {
            paintValues();
            confirmBoost(value);
            return;
        }
        // A locked, saved Boost preference can retain an above-unity target
        // without granting the additional gain (same semantics as L/R).
        profile.master=Levels.masterAllowed(value,profile.boost);
        apply();
    }
    private void set(int side,int value) {
        Output previous=device; refreshRoute();
        if (device!=previous || suppressed!=null) { paintValues(); return; }
        if (!profile.boost && value>100) { paintValues(); confirmBoost(); return; }
        // In a locked, enabled profile sliders adjust the saved target, not excess
        // gain. A canceled warning never replaces the target with the capped value.
        if (side==0) profile.left=Levels.allowed(value,profile.boost);
        else profile.right=Levels.allowed(value,profile.boost);
        apply();
    }
    private void apply() {
        updateLevels(); paintValues();
        device.save(this,profile);
        BalanceService.change(device,level[0],level[1],boostApproved());
        player.adjust();
    }
    private void paintValues() {
        boostSwitch.setChecked(profile.boost);
        boolean locked=!boostApproved() && (profile.boost || profile.master>100 || profile.left>100 || profile.right>100);
        boolean settingsAvailable=locked || approved || profile.boost;
        boostDetail.setVisibility(settingsAvailable ? View.VISIBLE : View.GONE);
        boostDetail.setText(locked ? getString(R.string.boost_locked_levels,signalPercent(level[0]),signalPercent(level[1])) :
                getString(autoBoostAllowed()?R.string.auto_boost_active:R.string.boost_review));
        boostDetail.setOnClickListener(settingsAvailable?v->confirmBoost():null);
        boostDetail.setFocusable(settingsAvailable);
        boostDetail.setMinHeight(settingsAvailable?u.dp(42):0);
        masterControl.setProgress(profile.master);
        masterValue.setText(profile.master+"%");
        masterTarget.setText(getString(R.string.master_effective,signalPercent(level[0]),signalPercent(level[1]))+
                (locked && profile.master>100?"\n"+getString(R.string.master_locked):""));
        masterTarget.setOnClickListener(locked && profile.master>100?v->confirmBoost():null);
        masterTarget.setFocusable(locked && profile.master>100);
        boolean room=profile.master==100 && getResources().getConfiguration().screenWidthDp>=340 &&
                getResources().getConfiguration().fontScale<=1.15;
        for (int i=0;i<2;i++) {
            controls[i].setMax((profile.boost || savedLevel(i)>100) ? Levels.MAX : Levels.UNITY);
            controls[i].setKeyProgressIncrement(1);
            controls[i].setProgress(savedLevel(i));
            gainLabels[i].setVisibility(level[i]>100 && room ? View.VISIBLE : View.GONE);
            if (level[i]>100 && room) gainLabels[i].setText(getString(R.string.db,Levels.db(level[i])));
            values[i].setText(savedLevel(i)+"%");
        }
    }
    private void reset() {
        Output previous=device; refreshRoute(); if (previous!=device) return;
        profile.disableBoost(); approved=false; profile.left=profile.right=profile.master=100;
        apply();
        note(getString(R.string.level_reset));
    }
    void note(String s) { Toast.makeText(this,s,Toast.LENGTH_SHORT).show(); }

    private void serviceChanged() {
        if (device==null || profile==null) return;
        // A Stop notification is an explicit preference change, even without an activity.
        profile.external=device.load(this).external;
        if (BalanceService.message==R.string.changed || BalanceService.message==R.string.disconnected) {
            approved=false; attempted=true; waiting=null; closeBoostDialog(); player.stop();
            updateLevels(); paintValues();
        }
        player.adjust(); serviceState();
    }
    private void serviceState() {
        boolean active=BalanceService.runningFor(device);
        enabled.setChecked(device.headphones && profile.external);
        String status=BalanceService.status(this);
        if (status==null) status=!device.headphones ? getString(R.string.local_only) :
                getString(BalanceService.startingFor(device)?R.string.starting:R.string.compatible);
        boolean retry=device.headphones && profile.external && !active && suppressed==null
                && BalanceService.message!=0 && BalanceService.message!=R.string.changed &&
                BalanceService.message!=R.string.disconnected && !BalanceService.startingFor(device);
        if (suppressed!=null) status=getString(R.string.route_blocked);
        if (retry) status+=" "+getString(R.string.retry_correction);
        info.setText(status);
        info.setOnClickListener(retry?v->{
            Output previous=device; refreshRoute();
            if (previous==device && profile.external) { waiting=device; launchService(); }
        }:null);
        info.setFocusable(retry);
        info.setTextColor(active ? GREEN : BalanceService.message==0?MUTED:GOLD);
        modeLink.setText(profile.sessions ? R.string.mode_sessions : R.string.mode_global);
    }
    private void toggle() {
        Output previous=device; refreshRoute();
        if (device!=previous) return;
        if (!device.headphones) {
            enabled.setChecked(false);
            new AlertDialog.Builder(this).setTitle(getString(R.string.need_headset))
                    .setMessage(getString(R.string.need_description))
                    .setPositiveButton(R.string.open_bt,(d,w)->openSettings(Settings.ACTION_BLUETOOTH_SETTINGS))
                    .setNegativeButton(getString(R.string.close),null).show();
            return;
        }
        attempted=true; profile.external=!profile.external;
        device.setExternal(this,profile.external);
        if (!profile.external) { waiting=null; BalanceService.stop(); BalanceService.message=0; serviceState(); return; }
        waiting=device; serviceState();
        if (Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED
                && !settings.getBoolean("asked",false)) {
            settings.edit().putBoolean("asked",true).apply();
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, NOTIFY);
        } else launchService();
    }
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results) {
        super.onRequestPermissionsResult(code,permissions,results);
        // POST_NOTIFICATIONS is optional; Android still exposes the FGS in its task manager.
        if (code==NOTIFY && visible && waiting!=null) launchService();
    }
    private void launchService() {
        if (!visible || !started) return;
        Output want=waiting; waiting=null;
        if (want==null || !want.same(device) || !want.same(Output.read(this))
                || !device.headphones || !profile.external || suppressed!=null || BalanceService.runningFor(device)
                || BalanceService.startingFor(device)) return;
        attempted=true;
        if (!profile.sessions && player.current()!=LocalPlayer.NONE) {
            // A local and a mix boost must never run on top of each other.
            player.pause(); player.closeEffect();
        }
        BalanceService.request(this,device,boostApproved()); serviceState();
    }
    private void chooseMode() {
        final Output previous=device;
        new AlertDialog.Builder(this).setTitle(getString(R.string.other_apps))
                .setItems(new String[]{getString(R.string.global), getString(R.string.individual),
                    getString(R.string.system_balance)}, (dialog,item)->{
                    if (item==2) { systemBalance();return; }
                    refreshRoute();
                    if (device!=previous || profile.sessions==(item==1)) return;
                    profile.sessions=item==1; device.save(this,profile);
                    BalanceService.stop(); BalanceService.message=0; attempted=false;
                    serviceState(); restoreOtherApps();
                }).setNegativeButton(getString(R.string.close),null).show();
    }
    private void help() {
        new AlertDialog.Builder(this).setTitle(getString(R.string.help))
            .setMessage(R.string.help_body)
            .setPositiveButton(getString(R.string.got_it),null).setNeutralButton(getString(R.string.balance_short),(d,w)->systemBalance()).show();
    }
    private void systemBalance() {
        new AlertDialog.Builder(this).setTitle(getString(R.string.balance_short))
            .setMessage(R.string.settings_body)
            .setPositiveButton(getString(R.string.open),(d,w)->{
                refreshRoute();
                profile.external=false; device.setExternal(this,false); waiting=null;
                BalanceService.stop(); serviceState();
                openSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS);
            }).setNegativeButton(getString(R.string.back),null).show();
    }
    private void openSettings(String action) {
        try { startActivity(new Intent(action)); }
        catch (ActivityNotFoundException e) { note(getString(R.string.settings_fail)); }
    }

    private void play(int side) {
        refreshRoute();
        if (player.current()==side && side!=LocalPlayer.FILE) { player.stop(); return; }
        if (player.loading()) { player.stop(); return; }
        if (side==LocalPlayer.FILE && player.playing() && player.current()==side) { player.pause();return; }
        if (!device.headphones) {
            final Output previous=device;
            new AlertDialog.Builder(this).setTitle(getString(R.string.no_bt))
                    .setMessage(getString(R.string.speaker_warning))
                    .setNegativeButton(getString(R.string.cancel),null)
                    .setPositiveButton(getString(R.string.play),(d,w)->{
                        refreshRoute(); if (device==previous && suppressed==null) player.start(side,uri,previous);
                    }).show();
        } else if (suppressed==null) player.start(side,uri,device);
        else note(getString(R.string.route_blocked));
    }

    void playState() {
        if (tests[0]==null) return;
        for (int i=0;i<3;i++) {
            boolean playing=player.current()==i;
            TextView test=tests[i];
            int accent=i==2?TEXT:colors[i];
            test.setText(playing?getString(R.string.stop):"▶  "+names[i]);
            test.setContentDescription(playing?getString(R.string.stop_test):getString(R.string.check,names[i]));
            test.setTextColor(playing ? PAPER : accent);
            test.setBackgroundTintList(ColorStateList.valueOf(playing ? accent : (i==0?0xff183632:i==1?0xff2d2743:TILE)));
        }
        fileText.setText(uri==null?getString(R.string.open_file):fileName);
        playerRow.setVisibility(uri==null?View.GONE:View.VISIBLE);
        boolean file=player.current()==LocalPlayer.FILE;
        playFile.setText(file && player.loading() ? getString(R.string.cancel_file) : file && player.playing()?getString(R.string.pause):getString(R.string.play_file));
        handler.removeCallbacks(tick);
        tick.run();
    }
    private final Runnable tick=new Runnable(){
        public void run() {
            int length=player.duration();
            timeline.setVisibility(length>0 ? View.VISIBLE:View.GONE);
            times.setVisibility(length>0 ? View.VISIBLE:View.GONE);
            if (length>0 && !seekTouch) {
                timeline.setMax(length);
                int ms=player.position();
                timeline.setProgress(ms);
                times.setText(time(ms)+" / "+time(length));
            }
            if (started && player.current()==LocalPlayer.FILE && player.playing()) handler.postDelayed(this,450);
        }
    };
    private String time(int ms) { return String.format(Locale.ROOT,"%d:%02d",ms/60000,ms/1000%60); }
    private void pick() {
        player.stop();
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("audio/*");
        try { startActivityForResult(i,PICK); }
        catch (ActivityNotFoundException e) { note(getString(R.string.no_picker)); }
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if (request!=PICK || result!=RESULT_OK || data==null || data.getData()==null) return;
        Uri selected=data.getData();
        if (!"content".equals(selected.getScheme())) { note(getString(R.string.pick_local));return; }
        uri=selected;
        fileName=getString(R.string.file);
        playState();
        new Thread(()->{
            try (Cursor cursor=getContentResolver().query(selected,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)) {
                if (cursor!=null && cursor.moveToFirst()) {
                    String name=cursor.getString(0);
                    if (!TextUtils.isEmpty(name)) handler.post(()->{
                        if (!isDestroyed() && selected.equals(uri)) { fileName=name;fileText.setText(name); }
                    });
                }
            } catch (RuntimeException ignored) {}
        },"file-label").start();
    }
}
