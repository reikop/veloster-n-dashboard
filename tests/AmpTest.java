package com.veloster.vehicle;

import java.util.Arrays;
import java.util.HashMap;

public final class AmpTest {
    public static final class Node {
        final int id;
        final Node[] items;
        final long key;
        final String title;
        public Node(int id,Node... items){this.id=id;this.items=items;key=0;title=null;}
        Node(long key,String title){this.key=key;this.title=title;id=title==null?0:1;items=null;}
        public Node getItemGroup(){return this;}
        public int getItemCnt(){return items.length;}
        public Node getObjItem(int i){return items[i];}
        public int getItemId(){return id;}
        public Node[] getItemGroupArray(){return items;}
        public long[] getItemLongArray(){return new long[]{key};}
        public String[] getItemStringArray(){return new String[]{title};}
    }
    public static Node row(long id,String name){
        return new Node(9,new Node(0L,name),new Node(id,null));
    }
    public static void main(String[] args)throws Exception{
        HashMap<Long,String> names=new HashMap<Long,String>();
        AmpQueue.collect(new Node(8,new Node(3,row(1," A "),row(2,"B"),row(3,"C"))),names);
        long[] order={3,1,2};
        String[] tracks=new String[order.length];
        assert AmpQueue.append(order,tracks,0,3,names)==3;
        assert Arrays.equals(tracks,new String[]{"C","A","B"});
        assert new AmpQueue(order,tracks,"A").current==1;
        assert new AmpQueue(order,tracks,"D").current==-1;
        assert new AmpQueue(null,new String[]{"A","B","A"},"A").current==-1;
        assert new AmpQueue(null,new String[]{"A",null},"A").current==-1;
        assert AmpSpectrum.session("USB")==11&&AmpSpectrum.session("iPod")==15;
        assert AmpSpectrum.session("Bluetooth")==13&&AmpSpectrum.session("Radio")==0;
        AmpSpectrum s=new AmpSpectrum(13);
        float[] levels=new float[32],caps=new float[32],wave=new float[AmpSpectrum.SAMPLES];
        byte[] fft=new byte[1024],pcm=new byte[1024];
        Arrays.fill(pcm,(byte)128);
        pcm[0]=(byte)255;
        fft[0]=fft[1]=127;
        s.accept(fft,pcm,44100,100);
        assert s.copy(levels,caps,wave,100)==44100&&wave[0]>.99f&&wave[1]==0;
        for(float v:levels)assert v==0;
        float[] meters=new float[2];
        String[] scale=s.copyDeck(levels,caps,meters,100);
        assert scale.length==7&&scale[0].equals("43");
        assert Math.abs(meters[0]+30.17)<.02&&Math.abs(meters[1]+.068)<.01;
        fft[2]=-96;fft[3]=96;
        s.accept(fft,null,44100,150);
        assert s.copy(levels,caps,wave,150)==44100&&levels[0]>.95f&&levels[1]==0&&wave[0]==0;
        assert s.copyDeck(levels,caps,meters,150)!=null&&Float.isNaN(meters[0])&&Float.isNaN(meters[1]);
        fft[2]=fft[3]=0;
        s.accept(fft,null,44100,250);
        assert s.copy(levels,caps,wave,250)==44100&&caps[0]>levels[0]&&levels[0]==0;
        assert s.copy(levels,caps,wave,551)==0;
        s.accept(new byte[128],null,96000,600);
        assert s.copy(levels,caps,wave,600)==96000&&caps[0]==0;
        assert s.copyDeck(levels,caps,meters,600)[0].equals("750")&&scale[0].equals("43");
        byte[] shortBuffer=new byte[128];
        shortBuffer[127]=(byte)255;
        s.accept(new byte[128],shortBuffer,44100,625);
        assert s.copy(levels,caps,wave,625)==44100&&wave[0]==-1&&wave[wave.length-1]>.99f;
        s.accept(null,null,0,650);
        assert s.copy(levels,caps,wave,650)==0;
        assert s.copyDeck(levels,caps,meters,650)==null;
        Arrays.fill(pcm,(byte)128);
        s.accept(fft,pcm,44100,700);
        assert s.copyDeck(levels,caps,meters,700)!=null&&meters[0]==Float.NEGATIVE_INFINITY&&meters[1]==Float.NEGATIVE_INFINITY;
        for(int i=0;i<pcm.length;i++)pcm[i]=(byte)((i&1)==0?64:192);
        s.accept(fft,pcm,44100,750);
        assert s.copyDeck(levels,caps,meters,750)!=null&&Math.abs(meters[0]+6.02)<.01&&meters[0]==meters[1];
        Arrays.fill(pcm,(byte)128);
        s.accept(fft,pcm,44100,800);
        assert s.copyDeck(levels,caps,meters,849)!=null&&meters[0]==Float.NEGATIVE_INFINITY&&meters[1]>-7;
        // Expire even if the next capture is late.
        assert s.copyDeck(levels,caps,meters,850)!=null&&meters[1]==Float.NEGATIVE_INFINITY;
        s.accept(fft,pcm,44100,950);
        assert s.copyDeck(levels,caps,meters,950)!=null&&meters[1]==Float.NEGATIVE_INFINITY;
        assert s.copyDeck(levels,caps,meters,1251)==null;

        for(AmpSpectrum.Mode mode:new AmpSpectrum.Mode[]{AmpSpectrum.Mode.CASSETTE,AmpSpectrum.Mode.CAR_AUDIO}){
            // A slow display sees the newest sample, with at most one frame requested.
            AmpSpectrum deck=new AmpSpectrum(15,mode);
            assert deck.accept(fft,pcm,44100,0);
            fft[2]=fft[3]=127;
            assert !deck.accept(fft,pcm,44100,12);
            assert deck.copyDeck(levels,caps,meters,12)[0].equals("43")&&levels[0]==1&&caps[0]==1;
            fft[2]=fft[3]=0;
            assert deck.accept(fft,pcm,44100,24);
            assert !deck.accept(fft,pcm,44100,60);
            assert deck.copyDeck(levels,caps,meters,60)!=null&&levels[0]==.5f&&caps[0]==1;
            assert deck.accept(fft,pcm,44100,108);
            assert deck.copyDeck(levels,caps,meters,108)!=null&&levels[0]==0&&caps[0]==1;
            assert deck.accept(fft,pcm,44100,120);
            assert deck.copyDeck(levels,caps,meters,120)!=null&&Math.abs(caps[0]-(1-8/180f))<.001f;
            assert deck.accept(fft,pcm,44100,310);
            assert deck.copyDeck(levels,caps,meters,310)!=null&&caps[0]==0;
            assert !deck.accept(fft,pcm,44100,322); // settled silence
            pcm[0]=0;
            assert deck.accept(fft,pcm,44100,334); // wave-only change
            assert deck.copyDeck(levels,caps,meters,334)!=null&&meters[1]==0;
            assert deck.accept(fft,null,44100,346);
            assert deck.copyDeck(levels,caps,meters,346)!=null&&Float.isNaN(meters[1]);
            assert deck.copyDeck(levels,caps,meters,647)==null;
            assert deck.accept(fft,null,44100,648); // signal returns even at the same level
            pcm[0]=(byte)128;
        }

        // Retro Audio consumes through copy(). Coalesce captures and detect trace
        // movement even when both the FFT and the two meters are unchanged.
        AmpSpectrum retro=new AmpSpectrum(15);
        assert retro.accept(fft,pcm,44100,0);
        fft[2]=fft[3]=127;
        assert !retro.accept(fft,pcm,44100,12);
        assert retro.copy(levels,caps,wave,12)==44100&&levels[0]==1;
        fft[2]=fft[3]=0;
        assert retro.accept(fft,pcm,44100,60);
        assert retro.copy(levels,caps,wave,60)==44100&&levels[0]==.5f&&caps[0]==1;
        assert retro.accept(fft,pcm,44100,108);
        assert retro.copy(levels,caps,wave,108)==44100&&levels[0]==0&&caps[0]==1;
        assert retro.accept(fft,pcm,44100,120);
        assert retro.copy(levels,caps,wave,120)==44100&&Math.abs(caps[0]-(1-8/180f))<.001f;
        assert retro.accept(fft,pcm,44100,310);
        assert retro.copy(levels,caps,wave,310)==44100&&caps[0]==0;
        assert !retro.accept(fft,pcm,44100,322);
        pcm[0]=0;
        assert retro.accept(fft,pcm,44100,334);
        retro.copy(levels,caps,wave,334);
        pcm[0]=(byte)128;pcm[1]=0;
        assert retro.accept(fft,pcm,44100,346);
        assert retro.copy(levels,caps,wave,346)==44100&&wave[0]==0&&wave[1]==-1;
        pcm[1]=(byte)128;
        retro.fall=.5f;
        fft[2]=fft[3]=127;
        assert retro.accept(fft,pcm,44100,358);
        fft[2]=fft[3]=0;
        assert !retro.accept(fft,pcm,44100,454);
        assert retro.copy(levels,caps,wave,454)==44100&&levels[0]==.5f;
        retro.fall=2;
        assert retro.accept(fft,pcm,44100,478);
        assert retro.copy(levels,caps,wave,478)==44100&&levels[0]==0;
        assert retro.copy(levels,caps,wave,779)==0;
        assert retro.accept(fft,pcm,44100,780);

        // The same capture can feed the seven- and five-band faces after a swipe.
        AmpSpectrum tape=new AmpSpectrum(15,AmpSpectrum.Mode.CASSETTE);
        AmpSpectrum.Bank seven=new AmpSpectrum.Bank(40,150,400,1000,2400,6000,12500);
        AmpSpectrum.Bank five=new AmpSpectrum.Bank(100,300,1000,3000,10000);
        for(int rate:new int[]{44100,48000}){
            for(int i=0;i<7;i++){
                int hz=new int[]{44,150,400,1000,2400,6000,12500}[i];
                byte[] tone=new byte[1024];
                tone[2*Math.round(hz*1024f/rate)]=127;
                long now=2000+500*i+(rate-44100);
                assert tape.accept(tone,pcm,rate,now);
                assert tape.copyDeck(levels,caps,meters,now,seven)!=null;
                assert tape.copyDeck(levels,caps,meters,now,five)!=null;
                for(int b=0;b<7;b++)assert b==i?seven.levels[b]>.99f:seven.levels[b]==0;
                int group=new int[]{0,0,1,2,3,4,4}[i];
                for(int b=0;b<5;b++)assert b==group?five.levels[b]>.99f:five.levels[b]==0;
                assert tape.copyDeck(levels,caps,meters,now+301,seven)==null;
            }
        }
    }
}
