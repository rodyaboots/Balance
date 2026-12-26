package ru.stereobalance.app;

/** Independent of Android runtime stubs. Run with the steps in README.md. */
public final class CheckLevels {
    private static void require(boolean ok) {
        if (!ok) throw new AssertionError();
    }
    private static void near(double a,double b) {
        require(Math.abs(a-b)<0.000002);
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
        System.out.println("301 gain levels, 90601 transitions, mute, headroom and double processing checks passed");
    }
}
