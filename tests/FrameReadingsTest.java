package com.veloster.vehicle;

/** Frame and plot storage belongs to the renderer. Public history must stay an independent copy. */
public final class FrameReadingsTest {
    public static void main(String[] args) throws Exception {
        checkHeldReadings();
        checkHeldLamps();
        Telemetry t=new Telemetry();
        Telemetry.Sample[] frame=new Telemetry.Sample[Telemetry.LABELS.length];
        Telemetry.Series plot=Telemetry.plotBuffer();
        byte[] packet={(byte)180,(byte)188};
        for(int i=0;i<=1600;i++)t.temperatures(i==1200?null:packet,250L*i);
        long now=400000;
        t.snapshot(now,frame);
        Telemetry.Sample saved=frame[1];
        Telemetry.Series savedPlot=t.history(1,now,300000);
        assert saved.valid&&savedPlot.times.length==1201;
        assert t.history(1,now,300000,plot)==plot&&plot.size()==1201;
        for(int i=0;i<plot.size();i++){
            assert plot.times[i]==100000L+i*250L;
            assert plot.valid[i]==(i!=800);
            assert plot.breakBefore[i]==(i==800||i==801);
        }
        assert t.history(1,350000,100000,plot).size()==401;
        assert plot.times[0]==250000&&plot.times[400]==350000;
        assert !plot.valid[200]&&plot.breakBefore[201];
        assert t.history(1,350001,100000,plot).size()==400;
        assert plot.times[0]==250250&&plot.times[399]==350000;
        assert t.history(1,99999,60000,plot).size()==0;
        assert t.history(1,460001,60000,plot).size()==0;
        assert t.history(1,now,60000,plot).size()==241;
        assert t.history(2,now,250,plot).size()==2&&plot.times[1]==now;
        assert t.history(13,now,60000,plot).size()==0;
        t.clear();
        t.snapshot(now,frame);
        assert !frame[1].seen&&saved.valid&&saved.seen;
        assert t.history(1,now,300000,plot).size()==0;
        assert savedPlot.times.length==1201&&savedPlot.times[0]==100000&&savedPlot.valid[0];
        checkTyreFrames(t,frame,plot);
        checkBlockBoundaries();
        checkTraceSampling();
        System.out.println("PASS shared frame and plot storage, wrapped/sparse/reset windows and lap sampling");
    }

    private static void checkHeldLamps(){
        Telemetry t=new Telemetry();
        Telemetry.Sample[] frame=new Telemetry.Sample[Telemetry.LABELS.length];
        t.hscanJsn(0xc7,0x5d,new byte[]{3,0,0,0},1000);
        t.hscanJsn(0xc7,0x22,new byte[]{2,0,0,0,0,0,0,0},1500);
        assert !t.displaySnapshot(2999,frame)&&t.displaySnapshot(3000,frame);
        assert t.warningLamps(3000)==Telemetry.ENGINE_LAMP;
        assert t.displayWarningLamps()==(Telemetry.ABS_WARN|Telemetry.TCS_OFF|Telemetry.ENGINE_LAMP);
        t.hscanJsn(0xc7,0x5d,new byte[4],3010);
        assert !t.displaySnapshot(3010,frame)&&t.displayWarningLamps()==Telemetry.ENGINE_LAMP;
        assert t.displaySnapshot(3600000,frame)&&t.warningLamps(3600000)==0;
        t.hscanJsn(0xc7,0x22,new byte[]{-1,-1,-1,-1,-1,-1,-1,-1},3600010);
        assert t.displayWarningLamps()==0;
        t.hscanJsn(0xc7,0x12,new byte[]{1,0,0,0,0,0,0,0},3600020);
        assert t.displayWarningLamps()==Telemetry.LOW_FUEL;
        t.restartSamples();
        assert t.displayWarningLamps()==0;
    }

    private static void checkHeldReadings() throws Exception {
        Telemetry t=new Telemetry();
        Telemetry.Sample[] frame=new Telemetry.Sample[Telemetry.LABELS.length];
        java.lang.reflect.Method put=Telemetry.class.getDeclaredMethod("put",int.class,float.class,boolean.class,long.class);
        put.setAccessible(true);
        long at=1000;
        for(int i=0;i<frame.length;i++){
            assert !t.displaySample(i,at).seen&&!t.displaySample(i,at).valid;
            put.invoke(t,i,0f,true,at-1);
            put.invoke(t,i,i+1f,true,at);
        }
        for(long age:new long[]{1999,2000,2001,29999,30000,30001,59999,60000,60001,3600000}){
            assert t.displaySnapshot(at+age,frame)==(age>=2000);
            for(int i=0;i<frame.length;i++){
                Telemetry.Sample a=frame[i],b=t.displaySample(i,at+age),live=t.sample(i,at+age);
                long limit=Telemetry.tyreTemperature(i)?30000:i>=Telemetry.TCS&&i<=Telemetry.ABS?2000:60000;
                assert a.seen&&a.ageMs==age&&a.value==i+1f&&a.valid;
                assert b.valid==a.valid&&b.ageMs==age&&b.value==a.value&&b.stale==a.stale;
                assert a.stale==live.stale&&live.valid==!a.stale;
                assert a.stale==(i!=Telemetry.DRIVE_MODE&&age>=limit);
                if(a.stale)assert !a.changed&&!b.changed;
            }
        }
        long later=at+3600000;
        assert t.history(1,later,300000).size()==0;
        t.temperatures(new byte[]{(byte)180,(byte)188},later);
        assert t.displaySample(1,later).value==95&&!t.displaySample(1,later).stale;
        t.temperatures(null,later+1);
        assert !t.displaySample(1,later+1).valid&&!t.displaySample(1,later+60001).valid;
        t.restartSamples();
        assert !t.displaySnapshot(later+60002,frame);
        for(Telemetry.Sample a:frame)assert !a.seen&&!a.valid;
    }

    private static void checkTyreFrames(Telemetry t,Telemetry.Sample[] frame,Telemetry.Series plot){
        t.enableTyreTemperature(true);
        byte[] reply=new byte[23];
        reply[0]=0x62;reply[1]=(byte)0xc0;reply[2]=0x0b;reply[16]=81;
        int wheel=Telemetry.TIRE_TEMP_RR;
        assert t.tyreReply(t.tyreSession(),reply,1000);
        t.snapshot(30999,frame);
        Telemetry.Sample reading=frame[wheel];
        assert reading.valid&&reading.value==31;
        assert t.history(wheel,30999,60000,plot).size()==1&&plot.values[0]==31;
        t.snapshot(31000,frame);
        assert frame[wheel].stale&&!frame[wheel].valid&&reading.valid;
        assert t.displaySnapshot(31000,frame)&&frame[wheel].valid&&frame[wheel].value==31;
        t.enableTyreTemperature(false);
        assert !t.displaySample(wheel,31001).seen;
        t.snapshot(31001,frame);
        assert !frame[wheel].seen&&t.history(wheel,31001,60000,plot).size()==0;
    }

    private static void checkBlockBoundaries(){
        Telemetry t=new Telemetry();
        Telemetry.Series out=Telemetry.plotBuffer();
        byte[] packet={(byte)180,(byte)188};
        long origin=1L<<35;
        for(int n=0;n<1201;n++){
            long at=origin+n*250L;
            if(n==63||n==1199)t.temperatures(null,at);
            t.temperatures(n==127||n==1200?null:packet,at+1);
            t.temperatures(packet,at); // Late receipt in this bucket cannot erase a break.
        }
        t.history(1,origin+300001,300000,out);
        assert out.size()==1201;
        for(int i=0;i<out.size();i++){
            assert out.times[i]==origin+i*250L+1;
            assert out.valid[i]==(i!=127&&i!=1200);
            assert out.breakBefore[i]==(i==63||i==127||i==128||i==1199||i==1200);
        }
        for(int i=1201;i<2402;i++)t.temperatures(packet,origin+i*250L+1);
        t.history(1,origin+2401L*250+1,300000,out);
        assert out.size()==1201;
        for(int i=0;i<out.size();i++)assert out.valid[i]&&out.breakBefore[i]==(i==0);
    }

    private static void checkTraceSampling(){
        CircuitSession session=new CircuitSession();
        long t=10000;
        assert !session.wantsChannels(t);
        session.choose(0);
        double step=session.trackPath.length/120;
        CircuitSessionTest.fix(session,-step/2,t);
        CircuitSessionTest.fix(session,step/2,t+=1000);
        assert !session.wantsChannels(session.lap.startAt-1);
        for(int i=0;i<CircuitSession.TRACE_MAX;i++){
            assert session.wantsChannels(t);
            session.channels(t,100,60,0,0);
            assert !session.wantsChannels(t+CircuitSession.TRACE_MS-1);
            t+=CircuitSession.TRACE_MS;
        }
        assert !session.wantsChannels(t);
        session.reset();
        assert !session.wantsChannels(t);
    }
}
