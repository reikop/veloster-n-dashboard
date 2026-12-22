package com.veloster.vehicle;

import java.util.ArrayList;
import java.util.List;

public final class RankingRefreshTest {
    static final String PUBLIC="{\"track\":\"inje\",\"laps\":[{\"nick\":\"A\",\"ms\":97000,\"at\":1}],\"sectors\":[[],[],[]]}";
    static final String TOKEN="ef".repeat(32);
    static class Server implements LapBoard.Net {
        final List<String> reads=new ArrayList<String>(),posts=new ArrayList<String>();
        String status="200";
        public String[] get(String query,String token){
            reads.add(query+" "+token);
            return new String[]{token==null?status:"403",PUBLIC};
        }
        public String[] post(String body){
            posts.add(body);
            return new String[]{"200","{\"nick\":\"NN\",\"token\":\""+TOKEN+"\"}"};
        }
    }
    public static void main(String[] args){
        final int[] wake={0};
        DragBoard d=new DragBoard();
        d.request(true);
        assert d.message().equals("인터넷 연결 시 갱신");
        RankingRefresh.connected(()->wake[0]++);
        assert d.due(100)&&d.message().equals("순위 불러오는 중…");
        d.failed(100);
        assert !d.due(30099)&&d.due(30100)&&d.message().contains("실패");
        d.request(false);assert !d.due(40000);
        d.request(true);assert wake[0]==1&&d.due(101);
        d.received(new DriveBoard.Board(5),null);
        assert !d.due(100000)&&d.board()!=null;
        d.stoppedSharing();assert d.due(102)&&wake[0]==2;
        d.request(false);d.stoppedSharing();assert !d.due(103);

        final LapBoard b=new LapBoard();
        Server net=new Server();
        b.refresh("my1");assert !b.due(1);
        b.refresh("inje");
        for(int i=0;i<500;i++)b.viewing("inje");
        assert wake[0]==3&&b.due(1);
        b.fetch(net,1);
        assert net.posts.isEmpty()&&net.reads.size()==1;
        assert net.reads.get(0).equals("?track=inje&layout="+CircuitSession.layout("inje")+" null");
        assert b.standings("inje").tabs()==4&&b.standings("inje").names[0][0].equals("A");
        assert !b.due(120000)&&b.due(120001);
        b.refresh("inje");net.status="500";b.fetch(net,3);
        assert !b.due(4)&&b.due(30003)&&b.message().contains("실패");
        b.viewing(null);assert !b.due(90000);
        b.lap("inje",CircuitSession.layout("inje"),90000,new long[]{30000,30000,30000});
        b.refresh("inje");net.status="200";b.sync(net,null,30010);
        assert net.posts.isEmpty()&&!b.shared()&&net.reads.size()==3;
        // A private request that fails must not prevent public viewing or disclose the local best.
        b.want("NN");b.sync(net,null,30011);
        assert net.posts.isEmpty()&&LapBoard.NO_VIN.equals(b.status());
        b.want("NN");
        Server delayed=new Server(){
            public String[] post(String body){b.off();return super.post(body);}
        };
        b.sync(delayed,"test-vin",30012);
        assert !b.shared()&&delayed.posts.size()==1&&delayed.posts.get(0).contains("claim");
        assert delayed.reads.size()==1&&delayed.reads.get(0).endsWith(" null");
        assert b.want("NN").equals("OK");
        b.refresh("inje");b.fetch(net,30013);
        assert net.posts.isEmpty()&&net.reads.size()==5&&net.reads.get(3).endsWith(TOKEN)&&net.reads.get(4).endsWith(" null");
        assert b.standings("inje")!=null;
        b.off();b.sync(net,"test-vin",30014);
        assert net.posts.isEmpty()&&net.reads.get(5).endsWith(" null");
        RankingRefresh.connected(null);
        System.out.println("PASS ranking views, anonymous reads, consent withdrawal, caching and retry");
    }
}
