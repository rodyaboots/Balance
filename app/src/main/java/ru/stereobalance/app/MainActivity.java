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
    private final String[] names={"Левый","Правый","Оба"};
    private Ui u;
    private AudioManager audio;
    private Output device;
    private LocalPlayer player;
    private SharedPreferences settings;
    private TextView outputTitle, outputDetail, info, modeLink, fileText, playFile, times;
    private SeekBar timeline;
    private Ui.Icon btIcon;
    private LinearLayout playerRow;
    private Switch enabled;
    private boolean visible, started, sessions, pending, seekTouch, watched, noisyRegistered;
    private Uri uri;
    private String fileName;
    private int waitingId=-1;
    private final BroadcastReceiver noisy=new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (AudioManager.ACTION_AUDIO_BECOMING_NOISY.equals(intent.getAction())) player.stop();
        }
    };
    private final AudioDeviceCallback routes=new AudioDeviceCallback() {
        @Override public void onAudioDevicesAdded(AudioDeviceInfo[] d) { refreshRoute(); }
        @Override public void onAudioDevicesRemoved(AudioDeviceInfo[] d) { refreshRoute(); }
    };
    private final Runnable poll=new Runnable() {
        @Override public void run() {
            if (!visible) return;
            refreshRoute();
            handler.postDelayed(this,1600);
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        u=new Ui(this);
        settings=getSharedPreferences("ui",MODE_PRIVATE);
        audio=getSystemService(AudioManager.class);
        player=new LocalPlayer(this,audio);
        sessions=settings.getBoolean("sessions",false);
        if (state!=null) {
            String s=state.getString("uri");
            if (s!=null) { uri=Uri.parse(s); fileName=state.getString("fileName","Аудиофайл"); }
        }
        build();
        refreshRoute();
        playState();
    }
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
        BalanceService.listener=this::serviceChanged;
        try { audio.registerAudioDeviceCallback(routes,handler); watched=true; }
        catch (RuntimeException ignored) {}
        IntentFilter f=new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY);
        try {
            if (Build.VERSION.SDK_INT>=33) registerReceiver(noisy,f,Context.RECEIVER_NOT_EXPORTED);
            else registerReceiver(noisy,f);
            noisyRegistered=true;
        } catch (RuntimeException ignored) {}
        refreshRoute();
        serviceChanged();
    }
    @Override protected void onResume() {
        super.onResume();
        visible=true;
        poll.run();
        if (waitingId!=-1) launchService();
    }
    @Override protected void onPause() {
        visible=false;
        handler.removeCallbacks(poll);
        super.onPause();
    }
    @Override protected void onStop() {
        started=false;
        if (watched) { audio.unregisterAudioDeviceCallback(routes); watched=false; }
        if (noisyRegistered) { unregisterReceiver(noisy); noisyRegistered=false; }
        BalanceService.listener=null;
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
        TextView title=u.put(top,u.text("Баланс",29,TEXT,true),0,WRAP,9,0);
        title.setLetterSpacing(-.028f);
        title.setAccessibilityHeading(true);
        u.put(top,u.iconButton("help","Как настроить баланс",MUTED,0x00000000,v->help()),44,44,0,0);

        LinearLayout bt=u.put(root,u.box(true),MATCH,WRAP,0,12);
        bt.setPadding(u.dp(13),u.dp(11),u.dp(13),u.dp(11));
        u.action(bt,0xff192436,20,v->openSettings(Settings.ACTION_BLUETOOTH_SETTINGS));
        btIcon=u.put(bt,u.icon("bt",BLUE,23),40,40,0,0);
        btIcon.setBackground(u.shape(0xff233858,14));
        LinearLayout metadata=u.put(bt,u.box(false),0,WRAP,12,0);
        outputTitle=u.put(metadata,u.text("",16,TEXT,true),MATCH,WRAP,0,0);
        outputTitle.setSingleLine(true);
        outputTitle.setEllipsize(TextUtils.TruncateAt.END);
        outputDetail=u.put(metadata,u.text("",13,BLUE,false),MATCH,WRAP,0,3);
        u.put(bt,u.icon("right",BLUE,18),22,26,3,0);

        LinearLayout channelCard=u.card(root,14);
        for (int i=0;i<2;i++) {
            final int side=i;
            LinearLayout labels=u.put(channelCard,u.box(true),MATCH,WRAP,0,i==0?0:13);
            u.put(labels,u.icon(i==0?"L":"R",colors[i],24),26,32,0,0);
            TextView name=u.put(labels,u.text(names[i],18,TEXT,true),0,WRAP,6,0);
            values[i]=u.put(labels,u.text("100%",25,colors[i],true),WRAP,WRAP,3,0);
            values[i].setLetterSpacing(-.02f);
            values[i].setFontFeatureSettings("tnum");
            name.setAccessibilityHeading(true);
            LinearLayout row=u.put(channelCard,u.box(true),MATCH,WRAP,0,6);
            u.put(row,u.iconButton("minus",names[i]+", тише на 1%",TEXT,TILE,
                    v->set(side,level[side]-1)),42,42,0,0);
            controls[i]=u.put(row,u.slider(colors[i],names[i]+" наушник"),0,46,0,0);
            controls[i].setOnSeekBarChangeListener(new SliderChange() {
                @Override public void onProgressChanged(SeekBar bar,int x,boolean fromUser) {
                    if (fromUser) set(side,x);
                }
            });
            u.put(row,u.iconButton("plus",names[i]+", громче на 1%",TEXT,TILE,
                    v->set(side,level[side]+1)),42,42,0,0);
            if (i==0) u.line(channelCard,12);
        }
        LinearLayout tools=u.put(root,u.box(true),MATCH,WRAP,0,8);
        TextView testHeading=u.put(tools,u.text("Проверка звука",17,TEXT,true),0,WRAP,3,0);
        testHeading.setAccessibilityHeading(true);
        TextView reset=u.put(tools,u.button("Сбросить",14,MUTED,0x00000000,15,v->reset()),WRAP,WRAP,2,0);
        reset.setContentDescription("Сбросить оба канала до 100%");
        LinearLayout group=u.put(root,u.box(true),MATCH,WRAP,0,0);
        for (int side:new int[]{0,2,1}) {
            final int s=side;
            tests[side]=u.put(group,u.button("",14,TEXT,TILE,15,v->play(s)),0,WRAP,side==0?0:7,0);
        }
        LinearLayout effect=u.card(root,17);
        LinearLayout header=u.put(effect,u.box(true),MATCH,WRAP,0,0);
        u.put(header,u.text("Другие приложения",17,TEXT,true),0,WRAP,0,0);
        enabled=u.put(header,new Switch(this),WRAP,WRAP,8,0);
        enabled.setMinHeight(u.dp(36));
        enabled.setContentDescription("Коррекция в других приложениях");
        enabled.setShowText(false);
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
        timeline=u.put(playerRow,u.slider(PURPLE,"Позиция воспроизведения"),MATCH,42,0,0);
        timeline.setOnSeekBarChangeListener(new SliderChange(){
            @Override public void onStartTrackingTouch(SeekBar bar) { seekTouch=true; }
            @Override public void onStopTrackingTouch(SeekBar bar) { seekTouch=false; player.seek(bar.getProgress()); }
            @Override public void onProgressChanged(SeekBar bar,int value,boolean fromUser) {
                if (fromUser && !seekTouch) player.seek(value);
            }
        });
        LinearLayout bottom=u.put(playerRow,u.box(true),MATCH,WRAP,0,0);
        playFile=u.put(bottom,u.button("Слушать",14,PAPER,PURPLE,15,v->play(LocalPlayer.FILE)),0,WRAP,0,0);
        times=u.put(bottom,u.text("",13,MUTED,false),WRAP,WRAP,14,0);
        u.put(root,u.button("Баланс в настройках Android  ↗",14,BLUE,0x00000000,14,v->systemBalance()),MATCH,WRAP,0,10);
    }
    private static class SliderChange implements SeekBar.OnSeekBarChangeListener {
        @Override public void onStartTrackingTouch(SeekBar bar) {}
        @Override public void onStopTrackingTouch(SeekBar bar) {}
        @Override public void onProgressChanged(SeekBar bar,int x,boolean fromUser) {}
    }

    private void refreshRoute() {
        Output current=Output.read(audio);
        if (current.same(device)) return;
        if (device!=null) {
            player.stop();
            if (BalanceService.running()) BalanceService.stop();
            waitingId=-1;
            BalanceService.message=null;
        }
        device=current;
        outputTitle.setText(device.name);
        outputDetail.setText(device.bluetooth ? "Bluetooth  •  Автосохранение" :
                device.available ? "Вывод мультимедиа  •  Bluetooth" : "Открыть Bluetooth");
        btIcon.tint(device.bluetooth?GREEN:BLUE);
        for (int i=0;i<2;i++) level[i]=device.read(this,i);
        paintValues();
        serviceState();
    }
    private void set(int side,int value) {
        level[side]=Levels.limit(value);
        apply();
    }
    private void apply() {
        paintValues();
        device.save(this,level[0],level[1]);
        BalanceService.change(device,level[0],level[1]);
        player.adjust();
    }
    private void paintValues() {
        for (int i=0;i<2;i++) {
            controls[i].setProgress(level[i]);
            values[i].setText(level[i]+"%");
        }
    }
    private void reset() {
        level[0]=100;
        level[1]=100;
        apply();
        note("Оба канала вернулись к 100%.");
    }
    void note(String s) { Toast.makeText(this,s,Toast.LENGTH_SHORT).show(); }

    private void serviceChanged() {
        pending=false;
        player.adjust();
        serviceState();
    }
    private void serviceState() {
        boolean active=BalanceService.running();
        enabled.setChecked(active || pending);
        enabled.setEnabled(!pending);
        String status=BalanceService.status();
        if (status==null) status=!device.bluetooth ?
                "Сейчас баланс работает только здесь. Для других приложений нужен Bluetooth." :
                "Сейчас ползунки меняют звук только здесь. Поддержка зависит от телефона и плеера.";
        info.setText(status);
        info.setTextColor(active ? GREEN : BalanceService.message==null?MUTED:GOLD);
        modeLink.setText("Режим: "+(sessions?"по плеерам":"общий звук")+"  ▾");
    }
    private void toggle() {
        refreshRoute();
        if (BalanceService.running()) { BalanceService.stop(); return; }
        if (pending) return;
        enabled.setChecked(false);
        if (!device.bluetooth) {
            new AlertDialog.Builder(this).setTitle("Нужны наушники")
                    .setMessage("Подключите гарнитуру по Bluetooth и выберите её для воспроизведения мультимедиа.")
                    .setPositiveButton("Bluetooth",(d,w)->openSettings(Settings.ACTION_BLUETOOTH_SETTINGS))
                    .setNegativeButton("Закрыть",null).show();
            return;
        }
        waitingId=device.deviceId;
        if (Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED
                && !settings.getBoolean("asked",false)) {
            settings.edit().putBoolean("asked",true).apply();
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, NOTIFY);
        } else launchService();
    }
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results) {
        super.onRequestPermissionsResult(code,permissions,results);
        if (code==NOTIFY && visible && waitingId!=-1) launchService();
    }
    private void launchService() {
        int id=waitingId;
        waitingId=-1;
        if (!started || id<0 || pending || BalanceService.running()) return;
        BalanceService.message=null;
        pending=true;
        serviceState();
        try {
            startForegroundService(new Intent(this,BalanceService.class).putExtra("id",id).putExtra("sessions",sessions));
            handler.postDelayed(()->{if (pending) serviceChanged();},3500);
        } catch (RuntimeException ex) {
            BalanceService.message="Системе не удалось включить коррекцию.";
            serviceChanged();
        }
    }
    private void chooseMode() {
        new AlertDialog.Builder(this).setTitle("Другие приложения")
                .setItems(new String[]{"Общий звук",
                    "По плеерам",
                    "Системный баланс Android"}, (dialog,item)->{
                    if (item==2) { systemBalance();return; }
                    if (sessions==(item==1)) return;
                    boolean old=BalanceService.running();
                    if (old) BalanceService.stop();
                    sessions=item==1;
                    settings.edit().putBoolean("sessions",sessions).apply();
                    BalanceService.message=null;
                    serviceState();
                    if (old && device.bluetooth) toggle();
                }).setNegativeButton("Закрыть",null).show();
    }
    private void help() {
        new AlertDialog.Builder(this).setTitle("Как настроить баланс")
            .setMessage("1. Подключите наушники и начните с небольшой громкости телефона. Отключите монофонический звук в Android.\n\n"+
                "2. Нажмите «Оба». Если звук смещён вправо, понемногу убавляйте правый наушник. Если влево — левый. Для точной настройки используйте − и +.\n\n"+
                "3. Включите «Другие приложения». В режиме «Общий звук» проверьте результат на привычной записи. Если разницы нет, выберите «По плеерам» и заново откройте плеер. Поддерживаются только плееры, которые сообщают об аудиосеансах.\n\n"+
                "100% — исходный уровень. Настройки сохраняются по имени гарнитуры. При смене выхода эффект отключается. Для звонков коррекция не предусмотрена.\n\n"+
                "Встроенный плеер работает, пока приложение на экране. При включённом общем эффекте он тоже использует этот эффект.")
            .setPositiveButton("Понятно",null).setNeutralButton("Баланс Android",(d,w)->systemBalance()).show();
    }
    private void systemBalance() {
        new AlertDialog.Builder(this).setTitle("Баланс Android")
            .setMessage("В специальных возможностях найдите «Баланс звука» или «Настройка аудио». Сдвиньте ползунок к более тихому наушнику.\n\n"+
                    "Системная настройка может влиять и на другие устройства. Чтобы не удваивать коррекцию, перед переходом приложение выключит свой фоновый эффект.")
            .setPositiveButton("Открыть",(d,w)->{
                BalanceService.stop();
                openSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS);
            }).setNegativeButton("Назад",null).show();
    }
    private void openSettings(String action) {
        try { startActivity(new Intent(action)); }
        catch (ActivityNotFoundException e) { note("Откройте настройки телефона вручную."); }
    }

    private void play(int side) {
        refreshRoute();
        if (player.current()==side && side!=LocalPlayer.FILE) { player.stop(); return; }
        if (player.loading()) { player.stop(); return; }
        if (side==LocalPlayer.FILE && player.playing() && player.current()==side) { player.pause();return; }
        if (!device.bluetooth) {
            new AlertDialog.Builder(this).setTitle("Звук без Bluetooth")
                    .setMessage("Звук может пойти через динамик телефона. Убавьте громкость перед проверкой.")
                    .setNegativeButton("Отмена",null)
                    .setPositiveButton("Воспроизвести",(d,w)->player.start(side,uri,false)).show();
        } else player.start(side,uri,true);
    }

    void playState() {
        if (tests[0]==null) return;
        for (int i=0;i<3;i++) {
            boolean playing=player.current()==i;
            TextView test=tests[i];
            int accent=i==2?TEXT:colors[i];
            test.setText(playing?"■  Стоп":"▶  "+names[i]);
            test.setContentDescription(playing?"Остановить проверку":"Проверить: "+names[i]);
            test.setTextColor(playing ? PAPER : accent);
            test.setBackgroundTintList(ColorStateList.valueOf(playing ? accent : (i==0?0xff183632:i==1?0xff2d2743:TILE)));
        }
        fileText.setText(uri==null?"Открыть аудиофайл":fileName);
        playerRow.setVisibility(uri==null?View.GONE:View.VISIBLE);
        boolean file=player.current()==LocalPlayer.FILE;
        playFile.setText(file && player.loading() ? "Отменить" : file && player.playing()?"Пауза":"Слушать");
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
        catch (ActivityNotFoundException e) { note("На телефоне нет средства выбора файлов."); }
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if (request!=PICK || result!=RESULT_OK || data==null || data.getData()==null) return;
        Uri selected=data.getData();
        if (!"content".equals(selected.getScheme())) { note("Выберите локальный аудиофайл.");return; }
        uri=selected;
        fileName="Аудиофайл";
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
