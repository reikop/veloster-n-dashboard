package com.veloster.vehicle;

public final class DeckMotionTest {
    private static void close(float a,float b){
        assert Math.abs(a-b)<.0001f:a+" != "+b;
    }
    public static void main(String[] args){
        DeckMotion.Needle n=new DeckMotion.Needle();
        n.follow(.1f,-1);
        n.follow(.7f,.05f);
        float attack=n.value()-.1f;
        assert attack>0&&attack<.6f;
        for(int i=1;i<4;i++)n.follow(.7f,.05f);
        assert n.value()>.73f&&n.value()<.76f;
        DeckMotion.Needle slowFrame=new DeckMotion.Needle();
        slowFrame.follow(.1f,-1);
        slowFrame.follow(.7f,.2f);
        close(n.value(),slowFrame.value());
        for(int i=0;i<14;i++)n.follow(.7f,.05f);
        close(n.value(),.7f);
        n.follow(.1f,.05f);
        assert .7f-n.value()<attack;
        n.follow(.1f,.25f);
        assert n.value()<.1f&&n.value()>.04f;
        n.follow(.8f,1);
        close(n.value(),.8f);
        for(int i=0;i<100;i++){
            n.follow(i%3==0?-1:2,.07f);
            assert n.value()>=0&&n.value()<=1;
        }
        DeckMotion m=new DeckMotion();
        m.includePeak(Float.NaN);
        m.includePeak(1f);
        close(m.boostRange(),1);
        close(m.boostRange()*DeckMotion.RED_FRACTION,.8f);
        m.includePeak(1.01f);
        close(m.boostRange(),1.5f);
        close(m.boostRange()*DeckMotion.RED_FRACTION,1.2f);
        m.update(500,null,0,1.7f,true);
        close(m.boostRange(),2);
        close(m.boostRange()*DeckMotion.RED_FRACTION,1.6f);
        close(m.boost.value(),.85f);
        m.update(600,null,0,.2f,true);
        close(m.boostRange(),2);
        m.reset();
        close(m.boostRange(),1);
        MediaState audio=new MediaState();
        audio.update(1,true,"First",false,null,true,0,true,100000,false,1000);
        audio.playback(1,1);
        m.update(1000,audio.snapshot(1000),.1f,.5f,false);
        m.update(1050,audio.snapshot(1050),.1f,.5f,false);
        assert m.playing&&m.leftAngle==0&&m.rightAngle==0;
        m.update(1100,audio.snapshot(1100),.7f,.3f,true);
        assert m.playing&&m.throttle.value()>.1f&&m.boost.value()<.5f;
        assert m.leftRadius()>m.rightRadius()&&Math.abs(m.leftAngle)<Math.abs(m.rightAngle);
        float full=m.leftRadius(),empty=m.rightRadius();
        audio.update(1,false,null,false,null,true,50000,false,-1,false,1200);
        m.update(1200,audio.snapshot(1200),0,0,true);
        close(m.leftRadius(),m.rightRadius());
        close((full*full+empty*empty)/(2*m.leftRadius()*m.leftRadius()),1);
        audio.playback(1,0);
        float l=m.leftAngle,r=m.rightAngle;
        m.update(1300,audio.snapshot(1300),1,1,true);
        assert !m.playing&&m.leftAngle==l&&m.rightAngle==r;
        audio.update(1,false,null,false,null,true,95000,false,-1,false,1400);
        m.update(1400,audio.snapshot(1400),0,0,true);
        assert m.leftRadius()<m.rightRadius()&&!m.playing&&m.rightAngle==r;
        audio.playback(1,1);
        m.update(1500,audio.snapshot(1500),0,0,true);
        assert m.playing&&Math.abs(m.leftAngle-l)>Math.abs(m.rightAngle-r);
        audio.update(1,false,null,false,null,true,101000,false,-1,false,1600);
        m.update(1600,audio.snapshot(1600),0,0,true);
        close(m.leftRadius(),empty);
        close(m.rightRadius(),full);
        assert !m.playing;
        audio.update(1,true,"New",false,null,false,-1,false,-1,false,1700);
        m.update(1700,audio.snapshot(1700),0,0,true);
        close(m.wound,.5f);
        audio.playback(1,-1);
        audio.update(1,false,null,false,null,true,1000,true,180000,false,2000);
        m.update(2000,audio.snapshot(2000),0,0,true);
        assert !m.playing;
        audio.update(1,false,null,false,null,true,2000,false,-1,false,3000);
        m.update(3000,audio.snapshot(3000),0,0,true);
        assert m.playing;
        m.update(4800,audio.snapshot(4800),0,0,true);
        assert !m.playing;
        m.reset();
        m.update(4900,null,.8f,.3f,true);
        assert !m.playing;
        close(m.throttle.value(),.8f);
        close(m.boost.value(),.3f);
        System.out.println("PASS: VU attack, overshoot, release, elapsed-time stability and tape transport");
    }
}
