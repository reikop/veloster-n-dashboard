package com.veloster.vehicle;

import java.util.ArrayList;
import java.util.List;

/** 기록: each finished lap becomes one CSV line with the same columns as the header. */
public final class LapLogTest {
    public static void main(String[] a){
        String l=LapLog.line(0,"inje",3,118900,new long[]{39630,-1,38930},171.6f,new float[]{150.4f,Float.NaN,201},"est:33333,66667");
        assert l.matches("\\d{4}-\\d\\d-\\d\\d \\d\\d:\\d\\d:\\d\\d,inje,3,118900,39630,,38930,172,150,,201,0-inje-L3,\"est:33333,66667\""):l;
        assert LapLog.line(0,"kic",1,150000,null,Float.NaN,null,null).endsWith(",kic,1,150000,,,,,,,,0-kic-L1,\"\""):"missing values stay empty";
        int columns=LapLog.HEADER.split(",").length;
        assert l.replace("\"est:33333,66667\"","x").split(",",-1).length==columns:"one value per header column";
        final List<String> got=new ArrayList<String>();
        final List<String> names=new ArrayList<String>();
        LapLog.attach(new LapLog.Sink(){public void add(String line,String name,String trace){got.add(line);names.add(name+"|"+trace);}});
        LapLog.add(0,"inje",1,0,null,Float.NaN,null,"est:1,2","x");
        LapLog.add(0,null,1,90000,null,Float.NaN,null,"est:1,2","x");
        assert got.isEmpty():"no lap time or no circuit: nothing kept";
        LapLog.add(5,"inje",2,90000,new long[]{30000,30000,30000},150,null,"est:33333,66667","TRACE");
        assert got.size()==1&&names.get(0).equals("5-inje-L2|TRACE");
        LapLog.attach(null);
        System.out.println("PASS lap log: one CSV line per lap, the header's columns, empty for missing values");
    }
}
