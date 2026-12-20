package com.veloster.vehicle;

import java.util.ArrayList;
import java.util.List;

/** Circuit rankings on the head unit: the nickname claim, bests kept until sent, the server's answers. */
public final class LapBoardTest {
    static final List<String> posts=new ArrayList<String>(),gets=new ArrayList<String>();
    static String[] next={"200","{}"};
    static boolean down;
    static final LapBoard.Net NET=new LapBoard.Net(){
        public String[] post(String json)throws Exception{if(down)throw new java.io.IOException();posts.add(json);return next;}
        public String[] get(String q,String token)throws Exception{if(down)throw new java.io.IOException();gets.add(q+" "+token);return new String[]{"200","{\"track\":\"inje\",\"laps\":[{\"nick\":\"\\uB808\\uC774\",\"ms\":91000,\"at\":1}],\"me\":{\"nick\":\"x\",\"lap\":{\"ms\":95000,\"rank\":3}}}"};}
    };
    public static void main(String[] a){
        LapBoard b=new LapBoard();
        String vin="KMHT0000TESTVXN01",token="ab".repeat(32);
        // names: the server's rule, checked here first
        for(String bad:new String[]{null,"","a","x".repeat(17),"<b>","a\nb","😀😀"})assert b.want(bad).equals("BAD"):bad;
        assert LapBoard.clean("  레이   N ").equals("레이 N");
        assert b.status().equals(LapBoard.NONE);
        assert b.want("레이 N").equals(LapBoard.WAIT)&&b.status().equals(LapBoard.WAIT);
        // no VIN: nothing is sent
        b.sync(NET,null,0);
        assert posts.isEmpty()&&b.status().equals(LapBoard.NO_VIN);
        // offline: the wish stays for the next sync
        b.want("레이 N");down=true;b.sync(NET,vin,0);down=false;
        assert b.status().equals(LapBoard.WAIT);
        next=new String[]{"200","{\"nick\":\"레이 N\",\"token\":\""+token+"\"}"};
        b.sync(NET,vin,0);
        assert posts.size()==1&&posts.get(0).contains("\"vin\":\""+vin+"\"")&&!posts.get(0).contains("token");
        assert b.nick().equals("레이 N")&&b.status().equals(LapBoard.OK);
        // a rename carries the token; a taken name is reported and dropped
        b.want("Ray");next=new String[]{"409","{\"error\":\"nick\"}"};b.sync(NET,vin,0);
        assert posts.get(1).contains("\"token\":\""+token+"\"")&&b.status().equals(LapBoard.TAKEN)&&b.nick().equals("레이 N");
        // laps: only improvements, sent once, the VIN never with them
        posts.clear();next=new String[]{"200","{\"track\":\"inje\"}"};
        b.lap("inje","est:33333,66667",95000,new long[]{30000,35000,30000});
        b.lap("inje","est:33333,66667",99000,new long[]{29000,-1,31000});
        b.sync(NET,vin,0);
        assert posts.size()==1:posts;
        String sent=posts.get(0);
        assert sent.contains("\"lap\":95000")&&sent.contains("\"sectors\":[29000,35000,30000]")&&!sent.contains(vin):sent;
        b.sync(NET,vin,1000);
        assert posts.size()==1:"nothing new, nothing sent";
        b.lap("inje","est:33333,66667",94000,new long[]{-1,-1,-1});
        b.sync(NET,vin,2000);
        assert posts.size()==2&&posts.get(1).contains("\"lap\":94000");
        // a failed send keeps the best for later
        b.lap("kic","map:52600,79600",150000,new long[]{60000,40000,50000});
        next=new String[]{"500","{}"};b.sync(NET,vin,3000);
        next=new String[]{"200","{}"};b.sync(NET,vin,4000);
        assert posts.size()==4&&posts.get(3).contains("\"track\":\"kic\"");
        // the viewed track's board, then not again for two minutes
        b.viewing("inje");gets.clear();
        b.sync(NET,vin,5000);b.sync(NET,vin,6000);
        assert gets.size()==0:"the lap answer already brought inje's board";
        b.sync(NET,vin,5000+130000);
        assert gets.size()==1&&gets.get(0).equals("?track=inje&layout=est:33333,66667 "+token):gets;
        String[] s=LapBoard.summary(b.board("inje"));
        assert s[0].equals("레이")&&s[1].equals("91000")&&s[2].equals("3")&&s[3].equals("95000"):java.util.Arrays.toString(s);
        // a token the server no longer knows is dropped
        b.lap("inje","est:33333,66667",93000,new long[]{-1,-1,-1});
        next=new String[]{"403","{\"error\":\"token\"}"};b.sync(NET,vin,200000);
        assert b.status().equals(LapBoard.OWNED);
        System.out.println("PASS circuit rankings on the head unit: nickname rule and claim, offline retry, bests sent once, boards");
    }
}
