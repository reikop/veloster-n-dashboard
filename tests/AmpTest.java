package com.veloster.vehicle;

import java.util.Arrays;
import java.util.HashMap;

public final class AmpTest {
    public static final class Node {
        final int id;
        final Node[] items;
        final long key;
        final String title;
        Node(int id,Node... items){this.id=id;this.items=items;key=0;title=null;}
        Node(long key,String title){this.key=key;this.title=title;id=title==null?0:1;items=null;}
        public Node getItemGroup(){return this;}
        public int getItemCnt(){return items.length;}
        public Node getObjItem(int i){return items[i];}
        public int getItemId(){return id;}
        public Node[] getItemGroupArray(){return items;}
        public long[] getItemLongArray(){return new long[]{key};}
        public String[] getItemStringArray(){return new String[]{title};}
    }
    private static Node row(long id,String name){
        return new Node(9,new Node(0L,name),new Node(id,null));
    }
    public static void main(String[] args)throws Exception{
        HashMap<Long,String> names=new HashMap<Long,String>();
        AmpQueue.collect(new Node(8,new Node(3,row(1," A "),row(2,"B"),row(3,"C"))),names);
        long[] order={3,1,2};
        assert Arrays.equals(AmpQueue.following("C",order,names),new String[]{"A","B"});
        assert AmpQueue.following("B",order,names).length==0;
        assert AmpQueue.following("A",new long[]{3,1,2,1},names)==null;
        assert AmpQueue.following("A",new long[]{1,9},names)==null;
        assert AmpQueue.following("D",order,names)==null;
        assert AmpQueue.following("A",new long[257],names)==null;
        assert AmpSpectrum.session("USB")==11&&AmpSpectrum.session("iPod")==15;
        assert AmpSpectrum.session("Bluetooth")==13&&AmpSpectrum.session("Radio")==0;
        AmpSpectrum s=new AmpSpectrum(13);
        float[] levels=new float[32],caps=new float[32],wave=new float[76];
        byte[] fft=new byte[1024],pcm=new byte[1024];
        Arrays.fill(pcm,(byte)128);
        pcm[0]=(byte)255;
        fft[0]=fft[1]=127;
        s.accept(fft,pcm,44100,100);
        assert s.copy(levels,caps,wave,100)==44100&&wave[0]>.99f&&wave[1]==0;
        for(float v:levels)assert v==0;
        fft[2]=-96;fft[3]=96;
        s.accept(fft,null,44100,150);
        assert s.copy(levels,caps,wave,150)==44100&&levels[0]>.95f&&levels[1]==0&&wave[0]==0;
        fft[2]=fft[3]=0;
        s.accept(fft,null,44100,250);
        assert s.copy(levels,caps,wave,250)==44100&&caps[0]>levels[0]&&levels[0]>0;
        assert s.copy(levels,caps,wave,551)==0;
        s.accept(new byte[128],null,96000,600);
        assert s.copy(levels,caps,wave,600)==96000&&caps[0]==0;
        s.accept(null,null,0,650);
        assert s.copy(levels,caps,wave,650)==0;
    }
}
