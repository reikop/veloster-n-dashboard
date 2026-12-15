package com.veloster.dashboard;

final class DestinationCheck {
    static final class Mock implements Destination.Sink {
        int calls;
        String state="READY";
        public String status(){return state;}
        public String send(Destination d){calls++;return "SENT";}
    }
    static Destination parse(String s)throws Exception{return Destination.parse(s.getBytes("UTF-8"));}
    static void run()throws Exception{
        String route="1234567890abcdef12345678\nroute\n서울시청\n서울 중구 세종대로 110\n37.5665200\n126.9779700";
        String search="aaaaaaaaaaaaaaaaaaaaaaaa\nsearch\n서울역 1번 출구\n\n\n";
        Destination p=parse(route),q=parse(search);
        assert p.route&&p.name.equals("서울시청")&&p.lon.equals("126.9779700")&&p.lat.equals("37.5665200");
        assert q!=null&&!q.route&&q.name.equals("서울역 1번 출구");
        for(String bad:new String[]{route.replace("route","execute"),route.replace("37.","47."),
            route.replace("126.","37."),route.replace("37.5665200","NaN"),route.replace("37.5665200","37e0"),
            route+"\n",route.replace("서울시청",""),search.replace("서울","\u0000"),search+"1",
            search.substring(1),search.replace("서울","\u202e"),search.replace("서울","\n")})
            assert parse(bad)==null;
        assert Destination.parse(new byte[]{(byte)0xff})==null;
        Destination.Gate gate=new Destination.Gate();Mock m=new Mock();
        m.state="WAIT";assert gate.submit(m,p,100).equals("WAIT");
        m.state="MOVING";assert gate.submit(m,p,200).equals("MOVING")&&m.calls==0;
        m.state="READY";assert gate.submit(m,p,300).equals("SENT")&&m.calls==1;
        assert gate.submit(m,p,400).equals("DUPLICATE")&&m.calls==1;
        assert gate.submit(m,q,500).equals("SLOW")&&m.calls==1;
        assert gate.submit(m,q,3000).equals("SENT")&&m.calls==2;
        Readings r=new Readings(new com.veloster.vehicle.Telemetry());
        assert r.destinationState(0).equals("WAIT")&&r.parkedState(0).equals("WAIT");
        r.data.units(new byte[]{0,0,0},100);r.data.speed(0,100);
        assert r.destinationState(110).equals("READY")&&r.parkedState(110).equals("READY");
        r.data.rearView(1);
        assert r.destinationState(115).equals("CAMERA")&&r.parkedState(115).equals("MOVING");
        r.data.rearView(0);r.data.speed(23,120);
        assert r.destinationState(130).equals("READY")&&r.parkedState(130).equals("MOVING");
        Destination.Gate moving=new Destination.Gate();Mock passenger=new Mock();
        passenger.state=r.destinationState(130);
        assert moving.submit(passenger,p,130).equals("SENT");
        assert moving.submit(passenger,p,200).equals("DUPLICATE");
        r.data.speed(87,2700);r.data.rearView(1);
        passenger.state=r.destinationState(2710);
        assert moving.submit(passenger,q,2710).equals("CAMERA")&&passenger.calls==1;
        r.data.rearView(0);passenger.state=r.destinationState(2720);
        assert r.parkedState(2720).equals("MOVING");
        assert moving.submit(passenger,q,2720).equals("SENT")&&passenger.calls==2;
        assert r.destinationState(5200).equals("WAIT")&&r.parkedState(5200).equals("WAIT");
        System.out.println("OK: moving route and search, parked-only operations, rear camera, stale signals and duplicates");
    }
}
