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
    static void readings(Telemetry t,long now,int... expected){
        for(int n=0;n<4;n++){
            Telemetry.Sample s=t.sample(Telemetry.TIRE_TEMP_FL+n,now);
            assert expected[n]==999?!s.valid:s.valid&&s.value==expected[n]:"wheel "+n+" "+s.value;
        }
    }
    static void independentOfPressure(){
        Telemetry t=new Telemetry();
        t.enableTyreTemperature(true);
        TyrePoll p=new TyrePoll(t,t.tyreSession(),0);
        assert !p.due(4999)&&p.due(5000);
        p.receive(0x30,reply(),5100);
        readings(t,5101,31,32,34,33);
        assert !t.sample(Telemetry.TPMS_FL,5101).seen;
        byte[] pressure=new byte[40];pressure[22]=1;pressure[23]=1;pressure[29]=35;
        t.additional(pressure,5200);
        assert !t.sample(Telemetry.TPMS_FL,15100).valid&&p.due(15100);
        p.receive(0x30,reply(),15200);
        pressure[23]=0;
        t.additional(pressure,15300);
        assert t.sample(Telemetry.TPMS_FL,15300).valid;
        assert !t.sample(Telemetry.TPMS_FL,75300).valid&&p.due(75300);
        p.receive(0x30,reply(),75400);
        readings(t,75401,31,32,34,33);
    }
    static void retryAcrossReaders(){
        Telemetry t=new Telemetry();
        t.enableTyreTemperature(true);
        long id=t.tyreSession();
        t.tyreMiss(id,1000);  // OEM service unavailable
        assert t.tyreRetryPending(30999)&&!t.tyreRetryPending(31000);
        TyrePoll p=new TyrePoll(t,id,31000);
        assert p.due(36000)&&!p.due(38500);  // timeout
        assert t.tyreRetryPending(68499)&&!t.tyreRetryPending(68500);
        t.tyreMiss(id,68500);  // service disconnected
        TyrePoll replacement=new TyrePoll(t,id,68501);
        assert !replacement.due(188499)&&replacement.due(188500);
        replacement.receive(0x30,reply(),188501);
        assert t.hasTyreTemperature(188502)&&!t.tyreRetryPending(188502);
        t.tyreMiss(id,188503);
        assert !t.tyreRetryPending(218503);
        t.enableTyreTemperature(false);
        assert !replacement.active()&&!replacement.due(218504);
        t.enableTyreTemperature(true);
        t.tyreMiss(id,218505);
        assert !t.tyreRetryPending(218505);
        t.tyreMiss(t.tyreSession(),218506);
        t.clear();
        assert !t.tyreRetryPending(218507);
    }
    public static void main(String[] args){
        independentOfPressure();
        retryAcrossReaders();
        Telemetry t=new Telemetry();
        assert !t.tyreEnabled()&&!t.tyreReply(-1,reply(),100);
        t.enableTyreTemperature(true);
        long id=t.tyreSession();
        TyrePoll p=new TyrePoll(t,id,0);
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
        p.ready(false,false,71001);assert !p.due(78000);
        p.ready(false,true,78001);assert p.due(83001);
        p.receive(0x30,reply(),85501);
        assert !p.due(85502);
        readings(t,85502,999,999,999,999);
        assert !p.due(115501)&&p.due(115502);
        p.receive(0x30,new byte[]{0x7f,0x22,0x31},115550);
        assert !p.due(145549)&&p.due(145550)&&!p.due(148050)&&p.active();
        assert t.tyreRetryPending(148050)&&!t.hasTyreTemperature(148050);
        p.ready(true,false,148051);p.ready(true,true,148052);
        assert !p.due(268049)&&p.due(268050)&&!p.due(268051);
        p.receive(0x30,new byte[]{0x7f,0x22,0x31},268100);
        assert !p.due(388099)&&p.due(388100);
        p.receive(0x30,reply(),388200);
        readings(t,388201,31,32,34,33);
        assert !p.due(398199)&&p.due(398200);
        assert !p.due(400700)&&!p.due(430699)&&p.due(430700);
        assert !p.due(433200)&&t.tyreRetryPending(433200);
        t.enableTyreTemperature(false);t.enableTyreTemperature(true);
        assert !p.active()&&!t.tyreRetryPending(433201);
        assert !t.tyreReply(id,reply(),433201);
        assert t.tyreReply(t.tyreSession(),reply(),433202)&&t.hasTyreTemperature(433202);
        t.enableTyreTemperature(false);
        readings(t,433203,999,999,999,999);
        t.enableTyreTemperature(true);
        long before=t.tyreSession();
        t.clear();
        assert !t.tyreReply(before,reply(),433204);
        System.out.println("PASS: pressure-independent BCM temperatures, automatic retry, recovery, source filtering, wheel order and expiry");
    }
}
