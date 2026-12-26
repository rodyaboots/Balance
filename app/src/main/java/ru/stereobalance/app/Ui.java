package ru.stereobalance.app;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;

final class Ui {
    static final int PAPER=0xff0e1118, SURFACE=0xff1a1e29, TILE=0xff282e3d, TEXT=0xfff4f6fc,
            MUTED=0xffb1bacd, EDGE=0xff333949, GREEN=0xff67e6c4, PURPLE=0xffb8a6ff, BLUE=0xff96c3ff,
            GOLD=0xffffcc92;
    static final int MATCH=-1, WRAP=-2;
    final Context c;
    Ui(Context context) { c = context; }
    int dp(int x) { return Math.round(c.getResources().getDisplayMetrics().density*x); }
    int dim(int x) { return x < 0 ? x : dp(x); }

    <V extends View> V put(LinearLayout parent, V child, int w, int h, int start, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dim(w),dim(h), w==0?1:0);
        p.setMargins(dp(start),dp(top),0,0);
        parent.addView(child,p);
        return child;
    }
    GradientDrawable shape(int color,int radius) {
        GradientDrawable b = new GradientDrawable();
        b.setColor(color);
        b.setCornerRadius(dp(radius));
        return b;
    }
    void action(View v, int color, int radius, View.OnClickListener tap) {
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33ffffff),
                shape(color,radius),shape(Color.WHITE,radius)));
        v.setFocusable(true);
        v.setOnClickListener(tap);
    }
    LinearLayout box(boolean row) {
        LinearLayout v = new LinearLayout(c);
        v.setOrientation(row ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        v.setGravity(row ? Gravity.CENTER_VERTICAL : Gravity.START);
        return v;
    }
    LinearLayout card(LinearLayout root, int top) {
        LinearLayout v = put(root,box(false),MATCH,WRAP,0,top);
        v.setBackground(shape(SURFACE,23));
        v.setPadding(dp(17),dp(16),dp(17),dp(16));
        return v;
    }
    TextView text(String value,int sp,int color,boolean medium) {
        TextView t = new TextView(c);
        t.setText(value);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(Typeface.create(medium?"sans-serif-medium":"sans-serif", Typeface.NORMAL));
        t.setIncludeFontPadding(false);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setLineSpacing(0,1.08f);
        return t;
    }
    TextView button(String value, int sp,int color, int background,int radius,View.OnClickListener tap) {
        TextView t = text(value,sp,color,true);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(46));
        t.setPadding(dp(6),dp(6),dp(6),dp(6));
        action(t,background,radius,tap);
        return t;
    }
    Icon icon(String kind,int color,int size) { return new Icon(c,kind,color,dp(size)); }
    Icon iconButton(String kind,String alt, int color,int bg,View.OnClickListener tap) {
        Icon v = icon(kind,color,21);
        action(v,bg,100,tap);
        v.setContentDescription(alt);
        return v;
    }
    void line(LinearLayout parent, int top) {
        View v = put(parent,new View(c),MATCH,1,0,top);
        v.setBackgroundColor(EDGE);
    }
    SeekBar slider(int accent, String description) {
        SeekBar s = new SeekBar(c);
        s.setMax(100);
        s.setKeyProgressIncrement(1);
        s.setContentDescription(description);
        s.setSplitTrack(false);
        s.setPadding(dp(15),0,dp(15),0);
        s.setProgressTintList(ColorStateList.valueOf(accent));
        s.setProgressBackgroundTintList(ColorStateList.valueOf(0xff42495d));
        s.setThumbTintList(null);
        GradientDrawable thumb = shape(accent,20);
        thumb.setSize(dp(22),dp(22));
        thumb.setStroke(dp(3),0xfff3f5fc);
        s.setThumb(thumb);
        s.setThumbOffset(dp(11));
        return s;
    }

    static final class Icon extends View {
        private final String kind;
        private final int size;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        Icon(Context c,String kind,int color,int size) {
            super(c);
            this.kind=kind;
            this.size=size;
            p.setColor(color);
            p.setStrokeWidth(2f);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
        }
        void tint(int color) { p.setColor(color); invalidate(); }
        @Override protected void onDraw(Canvas g) {
            super.onDraw(g);
            int save = g.save();
            float scale = Math.min(size,Math.min(getWidth(),getHeight()))/24f;
            g.translate(getWidth()*.5f,getHeight()*.5f);
            g.scale(scale,scale);
            g.translate(-12,-12);
            p.setStyle(Paint.Style.STROKE);
            path.reset();
            switch (kind) {
                case "wave":
                    p.setStrokeWidth(2.65f);
                    for (int i=0;i<6;i++) {
                        p.setColor(i<3?GREEN:PURPLE);
                        float h=new float[]{2,5,9,6,4,1.7f}[i];
                        g.drawLine(2+i*4,12-h,2+i*4,12+h,p);
                    }
                    break;
                case "bt":
                    path.moveTo(5,6); path.lineTo(17.5f,16.5f); path.lineTo(11,22); path.lineTo(11,2);
                    path.lineTo(17.5f,7.5f); path.lineTo(5,18); g.drawPath(path,p);
                    break;
                case "help":
                    g.drawCircle(12,12,9.1f,p);
                    path.moveTo(9.3f,9);
                    path.cubicTo(9.8f,5.7f,15.5f,6,15,9.5f);
                    path.cubicTo(14.8f,11.2f,12,11.4f,12,13.4f);
                    g.drawPath(path,p); g.drawPoint(12,16.9f,p); break;
                case "right":
                    path.moveTo(9,6);path.lineTo(15,12);path.lineTo(9,18);g.drawPath(path,p);break;
                case "L":
                case "R":
                    if (kind.equals("R")) g.scale(-1,1,12,12);
                    p.setStyle(Paint.Style.FILL);
                    path.moveTo(4,10);path.cubicTo(4,4,9,2,13,2);path.lineTo(14,2);
                    path.lineTo(14,12);path.lineTo(10,13);path.lineTo(10,19.5f);
                    path.cubicTo(10,23,4,23,4,19.5f);path.close();g.drawPath(path,p);
                    g.drawRoundRect(16,3,20.5f,11,1.8f,1.8f,p);
                    int color=p.getColor();p.setColor(SURFACE);g.drawCircle(7,18.8f,1.05f,p);p.setColor(color);
                    break;
                case "folder":
                    path.moveTo(2,7);path.quadTo(2,5,4,5);path.lineTo(9,5);path.lineTo(12,8);
                    path.lineTo(20,8);path.quadTo(22,8,22,10);path.lineTo(22,17);path.quadTo(22,19,20,19);
                    path.lineTo(4,19);path.quadTo(2,19,2,17);path.close();g.drawPath(path,p);break;
                case "plus":
                    g.drawLine(12,5.5f,12,18.5f,p);
                    // fall through
                case "minus":
                    g.drawLine(5.5f,12,18.5f,12,p);break;
            }
            g.restoreToCount(save);
        }
    }
}
