package com.veloster.dashboard;
import com.veloster.vehicle.Telemetry;

public final class TyrePollTest {
    static byte[] reply(){
        byte[] b=new byte[23];
        b[0]=0x62;b[1]=(byte)0xc0;b[2]=0x0b;
        b[3]=b[4]=(byte)255;
        for(int n=0;n<4;n++){b[7+4*n]=(byte)(160+n);b[8+4*n]=(byte)(81+n);b[9+4*n]=1;}
        return b;
    }
    static void pressure(Telemetry t,long at){
        byte[] b=new byte[40];b[22]=1;
        for(int n=0;n<4;n++)b[29+n*2]=(byte)(31+n);
        t.additional(b,at);
    }
    static void readings(Telemetry t,long now,int... expected){
        for(int n=0;n<4;n++){
            Telemetry.Sample s=t.sample(Telemetry.TIRE_TEMP_FL+n,now);
            assert expected[n]==999?!s.valid:s.valid&&s.value==expected[n]:"wheel "+n+" "+s.value;
        }
    }
    public static void main(String[] args){
        Telemetry t=new Telemetry();
        assert !t.tyreEnabled()&&!t.tyreReply(-1,reply(),100);
        t.enableTyreTemperature(true);
        long id=t.tyreSession();
        TyrePoll p=new TyrePoll(t,id,0);
        assert !p.due(5000);
        pressure(t,5001);
        p.receive(0x27,new byte[]{0x62},5002);
        assert !p.due(15001)&&p.due(15002)&&!p.due(15003);
        byte[] wrong=reply();wrong[2]=12;
        p.receive(0x30,wrong,15100);
        p.receive(0x24,reply(),15101);
        p.receive(0x30,java.util.Arrays.copyOf(reply(),22),15102);
        p.receive(0x30,java.util.Arrays.copyOf(reply(),24),15103);
        readings(t,15200,999,999,999,999);
        p.receive(0x30,reply(),15210);
        readings(t,15211,31,32,34,33);
        assert !p.due(25209)&&p.due(25210);
        byte[] mixed=reply();mixed[8]=0;mixed[12]=-1;mixed[20]=40;
        p.receive(0x30,mixed,25300);
        readings(t,25301,999,999,-10,33);
        readings(t,55300,999,999,999,999);
        assert t.sample(Telemetry.TPMS_FL,55300).valid;
        assert !p.due(70000);
        pressure(t,71000);
        p.ready(false,false,71001);assert !p.due(78000);
        p.ready(false,true,78001);assert p.due(83001);
        p.receive(0x30,reply(),85501);
        assert !p.due(85502);
        readings(t,85502,999,999,999,999);
        assert !p.due(115501)&&p.due(115502);
        p.receive(0x30,new byte[]{0x7f,0x22,0x31},115550);
        pressure(t,145550);
        assert p.due(145550)&&!p.due(148050)&&!p.active();
        assert !p.due(190000);
        t.endTyreSession(id);assert t.tyreStopped();
        assert !t.hasTyreTemperature(190000);
        t.enableTyreTemperature(false);t.enableTyreTemperature(true);
        t.endTyreSession(id);assert !t.tyreStopped();
        assert !t.tyreReply(id,reply(),190001);
        assert t.tyreReply(t.tyreSession(),reply(),190002)&&t.hasTyreTemperature(190002);
        t.enableTyreTemperature(false);
        readings(t,190003,999,999,999,999);
        t.enableTyreTemperature(true);
        long before=t.tyreSession();
        t.clear();
        assert !t.tyreReply(before,reply(),190004);
        System.out.println("PASS: BCM tyre response, permission, cadence, timeouts, source filtering, wheel order and expiry");
    }
}
