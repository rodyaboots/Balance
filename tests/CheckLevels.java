package ru.stereobalance.app;

/** Independent of Android runtime stubs. Run with the steps in README.md. */
public final class CheckLevels {
    private static void require(boolean ok) {
        if (!ok) throw new AssertionError();
    }
    private static void near(double a,double b) {
        require(Math.abs(a-b)<0.000002);
    }
    private static double referenceLinear(int channel) {
        double x=channel/100.0;
        return channel<=100?x*x:x;
    }
    private static void combinedChecks() {
        require(Levels.masterLimit(Integer.MIN_VALUE)==50 && Levels.masterLimit(Integer.MAX_VALUE)==300);
        require(Levels.masterAllowed(300,false)==100 && Levels.masterAllowed(300,true)==300);
        require(Levels.masterAllowed(-20,false)==50 && Levels.masterAllowed(-20,true)==50);
        require(Levels.combined(100,100,50,0,true)==71); // 0.5x amplitude, nearest old-scale point.
        require(Levels.combined(100,100,200,0,true)==200);
        require(Levels.combined(200,100,300,0,true)==300 && Levels.combined(200,100,300,1,true)==150);
        require(Levels.combined(300,200,300,0,true)==300 && Levels.combined(300,200,300,1,true)==200);
        require(Levels.combined(300,50,300,0,false)==100 && Levels.combined(300,50,300,1,false)==50);
        require(Levels.combined(300,50,50,0,false)==71 && Levels.combined(300,50,50,1,false)==35);
        require(Levels.combined(0,0,300,0,true)==0 && Levels.combined(0,0,300,1,true)==0);
        require(Levels.combined(Integer.MIN_VALUE,Integer.MAX_VALUE,Integer.MAX_VALUE,0,true)==0);
        require(Levels.combined(Integer.MIN_VALUE,Integer.MAX_VALUE,Integer.MAX_VALUE,1,true)==300);

        for (boolean boost:new boolean[]{false,true}) {
            int cap=boost?300:100;
            for (int l=0;l<=300;l++) for (int r=0;r<=300;r++) {
                // Unity master must preserve the previous implementation EXACTLY, not
                // merely approximately or by renormalizing the locked channel ratio.
                require(Levels.combined(l,r,100,0,boost)==Math.min(l,cap));
                require(Levels.combined(l,r,100,1,boost)==Math.min(r,cap));
            }
            // Exhaust every old scale level and 251 master steps with balanced and
            // deliberately unequal stereo pairs, near unity, saturation and silence.
            int[] others={0,1,5,39,50,99,100,101,150,230,299,300};
            for (int l=0;l<=300;l++) for (int r:others) {
                int prevL=0,prevR=0;
                double gl=referenceLinear(Math.min(l,cap)),gr=referenceLinear(Math.min(r,cap));
                for (int m=50;m<=300;m++) {
                    int outL=Levels.combined(l,r,m,0,boost),outR=Levels.combined(l,r,m,1,boost);
                    require(outL>=0 && outL<=cap && outR>=0 && outR<=cap);
                    require(outL>=prevL && outR>=prevR);
                    prevL=outL; prevR=outR;
                    if (l==0) require(outL==0);
                    if (r==0) require(outR==0);
                    if (l==r) require(outL==outR);
                    if (l>=r) require(outL>=outR);
                    double f=Math.min(Math.min(m,cap)/100.0,cap/100.0/Math.max(gl,gr));
                    // Measure against the ideal common gain in original amplitude
                    // units. At most half a legacy slider step of quantization in
                    // percentage units is unavoidable, plus float representation.
                    double idealL=gl*f,idealR=gr*f;
                    double targetL=idealL<=1?Math.sqrt(idealL)*100:idealL*100;
                    double targetR=idealR<=1?Math.sqrt(idealR)*100:idealR*100;
                    require(Math.abs(outL-targetL)<=0.50001);
                    require(Math.abs(outR-targetR)<=0.50001);
                    for (int effective:new int[]{outL,outR}) {
                        // Same cap and split gain in local preview, file player and
                        // existing global/session processor. No extra multiplication.
                        double linear=Levels.linear(effective);
                        near(Levels.preview(effective,true,false)*3,linear);
                        near(Levels.file(effective,false)*Math.max(1,linear),linear);
                        require(Levels.preview(effective,false,false)==0);
                    }
                }
            }
        }
        // Check a few exact amplitude ratios in the saturated master path and an
        // unsaturated asymmetric pair. Panning is never lost due to independent clipping.
        near(Levels.linear(Levels.combined(200,100,300,0,true)) /
                Levels.linear(Levels.combined(200,100,300,1,true)),2d);
        near(Levels.linear(Levels.combined(300,100,300,0,true)) /
                Levels.linear(Levels.combined(300,100,300,1,true)),3d);
    }
    private static void fallbackChecks() {
        near(Levels.fileFallback(200,100),1);
        near(Levels.fileFallback(100,200),0.5);
        near(Levels.fileFallback(150,300),0.5);
        near(Levels.fileFallback(100,100),1);
        require(Levels.fileFallback(0,300)==0f && Levels.fileFallback(300,0)==1f);
        require(Levels.fileFallback(Integer.MIN_VALUE,Integer.MAX_VALUE)==0f);
        require(Levels.fileFallback(Integer.MAX_VALUE,Integer.MIN_VALUE)==1f);
        int masterL=Levels.combined(100,50,200,0,true);
        int masterR=Levels.combined(100,50,200,1,true);
        near(Levels.fileFallback(masterL,masterR),1);
        require(Math.abs(Levels.fileFallback(masterR,masterL)-0.25)<0.003);
        for (int l=0;l<=300;l++) for (int r=0;r<=300;r++) {
            double gl=Levels.linear(l),gr=Levels.linear(r);
            double fl=Levels.fileFallback(l,r),fr=Levels.fileFallback(r,l);
            double peak=Math.max(1d,Math.max(gl,gr));
            require(fl>=0 && fl<=1 && fr>=0 && fr<=1);
            near(fl*peak,gl);
            near(fr*peak,gr);
            near(fl*gr,fr*gl); // both sides preserve their relative amplitude
            if (l==0) require(fl==0);
            if (r==0) require(fr==0);
            if (l<=100 && r<=100) {
                require(fl==Levels.file(l,false) && fr==Levels.file(r,false));
            } else near(Math.max(fl,fr),1);
        }
    }
    public static void main(String[] args) {
        require(Levels.linear(-1)==0f && Levels.linear(301)==3f);
        require(Levels.linear(100)==1f && Levels.linear(0)==0f);
        require(Levels.db(0)==-96f && Levels.db(100)==0f);
        near(Levels.db(200),6.02059991);
        near(Levels.db(300),9.54242509);
        for (int i=0;i<=300;i++) {
            float linear=Levels.linear(i);
            require(linear>=0f && linear<=3f);
            require(Levels.allowed(i,true)==i);
            require(Levels.allowed(i,false)==Math.min(i,100));
            near(linear,i<=100?Math.pow(i/100.0,2):i/100.0);
            if (i>0) {
                require(linear>Levels.linear(i-1));
                near(Math.pow(10,Levels.db(i)/20.0),linear);
            }
            for (boolean mix:new boolean[]{false,true}) {
                require(Levels.preview(i,false,mix)==0f);
                float preview=Levels.preview(i,true,mix),file=Levels.file(i,mix);
                require(preview>=0 && preview<=1 && file>=0 && file<=1);
                near(preview*3*(mix?linear:1),linear);
                near(file*(mix?linear:Math.max(linear,1f)),linear);
            }
            for (int other=0;other<=300;other++) {
                int next=Levels.step(i,other);
                if (other<=i) require(next==other);
                if (other>i) require(next>i && next<=other && next<=Math.max(i,100)+5);
            }
        }
        int x=100;
        for (int n=0;n<40;n++) x=Levels.step(x,300);
        require(x==300);
        combinedChecks();
        fallbackChecks();
        System.out.println("301 gain levels, 90601 transitions, 1,813,224 master/stereo combinations, 90,601 file fallback pairs, mute, headroom and double processing checks passed");
    }
}
