package com.veloster.carplayhub;

import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.TimeZone;
import static com.veloster.carplayhub.BrightnessProfiles.*;
import static com.veloster.carplayhub.BrightnessProfiles.Result.*;

public final class BrightnessProfilesTest {
    private static final class Screen implements Display,Backup {
        int dim,manual=500,min=10,modeWrites,levelWrites,saves,original=-1,old=-1;
        boolean day=true,allowSave=true,acceptDim=true,acceptLevel=true;
        public int mode(){return dim;}
        public int minimum(){return min;}
        public int level(){return manual;}
        public boolean daylight(){return day;}
        public void setMode(int n){
            assert saves==1&&n>=0&&n<=3;
            modeWrites++;
            if(acceptDim)dim=n;
        }
        public void setLevel(int n){
            assert dim==MANUAL&&saves==1&&n>=min&&n<=MAX;
            levelWrites++;
            if(acceptLevel)manual=n;
        }
        public void close(){}
        public boolean save(int d,int n){
            assert ++saves==1&&modeWrites==0&&levelWrites==0;
            original=d;old=n;
            return allowSave;
        }
    }
    private static Calendar at(int month,int date,int h,int m){
        Calendar t=new GregorianCalendar(TimeZone.getTimeZone("Asia/Seoul"));
        t.clear();
        t.set(2026,month-1,date,h,m,0);
        return t;
    }
    public static void main(String[] args){
        Calendar day=at(12,23,12,0),night=at(12,23,20,0);
        assert select(12,454,true)==NIGHT&&select(12,454,false)==NIGHT;
        assert select(12,455,true)==DAY&&select(12,455,false)==LIGHTS;
        assert select(12,1034,true)==DAY&&select(12,1034,false)==LIGHTS;
        assert select(12,1035,true)==NIGHT&&select(12,1035,false)==NIGHT;
        assert nextChange(at(12,31,23,59))==466*60000L;
        assert nextChange(at(12,23,7,34))==60000L;
        assert nextChange(at(12,23,7,35))==580*60000L;
        assert nextChange(at(12,23,17,15))==(1440-580)*60000L;
        assert clamp(-1)==MIN&&clamp(500)==MAX;
        // Stock Settings: slider 100 -> service 1000, service 500 -> slider 50.
        assert toOem(MAX)==1000&&toOem(DEFAULTS[DAY])==800&&fromOem(500)==50&&fromOem(-1)==-1;
        assert minimumFromOem(0)==0&&minimumFromOem(10)==1&&minimumFromOem(15)==2&&minimumFromOem(-1)==-1;
        assert stock(5,0)&&stock(50,0)&&!stock(5,10)&&!stock(500,0)&&!stock(-1,0);

        Screen s=new Screen();
        BrightnessProfiles b=new BrightnessProfiles();
        assert b.apply(s,s,day,DEFAULTS)==APPLIED;
        assert s.original==0&&s.old==-1&&s.dim==MANUAL&&s.manual==80&&b.active==DAY;
        for(int i=0;i<30;i++)assert b.apply(s,null,day,DEFAULTS)==APPLIED;
        assert s.modeWrites==1&&s.levelWrites==1;
        s.day=false;
        assert b.apply(s,null,day,DEFAULTS)==APPLIED&&s.manual==55&&b.active==LIGHTS;
        assert b.apply(s,null,night,DEFAULTS)==APPLIED&&s.manual==30&&b.active==NIGHT;
        s.day=true;
        assert b.apply(s,null,night,DEFAULTS)==APPLIED&&s.manual==30&&s.levelWrites==3;
        b=new BrightnessProfiles(); // restart: retain the stored backup
        assert b.apply(s,null,night,DEFAULTS)==APPLIED&&s.levelWrites==3;
        assert b.restore(s,s.original,s.old)&&s.dim==0&&s.levelWrites==3;

        for(int mode=0;mode<=MANUAL;mode++){
            s=new Screen();s.dim=mode;s.manual=64;s.min=25;
            b=new BrightnessProfiles();
            assert b.apply(s,s,night,new int[]{101,0,0})==APPLIED&&s.manual==25;
            assert b.apply(s,null,day,new int[]{101,0,0})==APPLIED&&s.manual==100;
            assert b.restore(s,s.original,s.old)&&s.dim==mode&&s.manual==64;
        }

        s=new Screen();s.dim=MANUAL;
        b=new BrightnessProfiles();
        assert b.apply(s,s,day,DEFAULTS)==UNAVAILABLE;
        s.dim=-1;
        assert b.apply(s,s,day,DEFAULTS)==UNAVAILABLE;
        s.dim=0;s.min=-1;
        assert b.apply(s,s,day,DEFAULTS)==UNAVAILABLE;
        assert s.saves==0&&s.modeWrites==0&&s.levelWrites==0;
        s.min=10;s.allowSave=false;
        assert b.apply(s,s,day,DEFAULTS)==FAILED&&s.modeWrites==0&&s.levelWrites==0;

        s=new Screen();s.acceptDim=false;
        assert b.apply(s,s,day,DEFAULTS)==FAILED&&s.levelWrites==0;
        s=new Screen();s.acceptLevel=false;
        assert b.apply(s,s,day,DEFAULTS)==FAILED;
        s.acceptDim=false;
        assert !b.restore(s,s.original,s.old);
        s.acceptDim=true;
        assert b.restore(s,s.original,s.old)&&s.dim==0;
        s=new Screen();
        assert b.apply(s,s,day,DEFAULTS)==APPLIED;
        s.dim=2;
        assert b.apply(s,null,night,DEFAULTS)==OVERRIDDEN&&s.dim==2;
        assert b.restore(s,s.original,s.old)&&s.dim==2;
        s.dim=MANUAL;s.manual=45;
        assert b.apply(s,null,night,DEFAULTS)==OVERRIDDEN;
        assert b.restore(s,s.original,s.old)&&s.manual==45&&s.dim==MANUAL;
        // A stock manual level below the slider minimum is backed up and restored as is.
        s=new Screen();s.dim=MANUAL;s.manual=5;s.min=1;
        b=new BrightnessProfiles();
        assert b.apply(s,s,day,DEFAULTS)==APPLIED&&s.old==5&&s.manual==80;
        assert b.restore(s,s.original,s.old)&&s.dim==MANUAL&&s.manual==5;
        System.out.println("PASS: display profiles, bounds, event deduplication, restart, restore and OEM override");
    }
}
