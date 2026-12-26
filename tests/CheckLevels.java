package ru.stereobalance.app;

/** A tiny JVM test independent of Android runtime stubs. */
public final class CheckLevels {
    private static void require(boolean ok) {
        if (!ok) throw new AssertionError();
    }
    public static void main(String[] args) {
        require(Levels.linear(-1)==0f && Levels.linear(101)==1f);
        require(Levels.linear(100)==1f && Levels.linear(0)==0f);
        require(Levels.db(0)==-96f && Levels.db(100)==0f);
        for (int i=0;i<=100;i++) {
            float linear=Levels.linear(i);
            require(linear>=0f && linear<=1f);
            if (i>0) {
                require(linear>Levels.linear(i-1));
                require(Math.abs(Math.pow(10,Levels.db(i)/20.0)-linear)<1e-6);
            }
            for (boolean mix:new boolean[]{false,true}) {
                require(Levels.player(i,false,mix)==0f);
                require(Levels.player(i,true,mix)==(mix?1f:linear));
            }
        }
        System.out.println("101 levels, clipping, mute, channel isolation and mix bypass OK");
    }
}
