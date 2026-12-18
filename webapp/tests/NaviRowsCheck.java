package com.veloster.dashboard;

final class NaviRowsCheck {
    static final String[] COLUMNS={"Info_Name","Info_Address","Info_Distance","Info_Latitude","Info_Longitude","Info_Oilprice"};
    static void run(){
        assert NaviRows.keyword("스타벅스")&&NaviRows.keyword("서울역 1번 출구");
        for(String bad:new String[]{null,""," 스타벅스","스타벅스\n","a\u202eb","x\u0000",new String(new char[61]).replace('\0','가')})
            assert !NaviRows.keyword(bad);
        // as printed by `content query` on the car (2026-12-18), plus a comma in a name and odd rows
        String out="Row: 0 Info_Name=스타벅스 대전신흥역DT점, Info_Address=대전 동구 판암동 (판암2동) 600, Info_Distance=1.1 km, "+
            "Info_Latitude=36.319054, Info_Longitude=127.45105, Info_Oilprice=0\n"+
            "Row: 1 Info_Name=대동현대셀프주유소 (HD현대오일뱅크), Info_Address=대전 동구, 대동, Info_Distance=570 m, "+
            "Info_Latitude=36.3301, Info_Longitude=127.4422, Info_Oilprice=1779\n"+
            "Row: 2 Info_Name=바다 건너, Info_Address=, Info_Distance=3 km, Info_Latitude=10.5, Info_Longitude=127.1, Info_Oilprice=0\n"+
            "Row: 3 Info_Name=NULL, Info_Address=x, Info_Distance=1 m, Info_Latitude=36.1, Info_Longitude=127.1, Info_Oilprice=0\n"+
            "Row: 4 Info_Name=탭\t이름, Info_Address=NULL, Info_Distance=?, Info_Latitude=36.2, Info_Longitude=127.2, Info_Oilprice=99999999\n"+
            "No result found.\n";
        String[] lines=NaviRows.rows(out,COLUMNS).split("\n",-1);
        assert lines.length==4&&lines[0].isEmpty():java.util.Arrays.toString(lines);
        assert lines[1].equals("스타벅스 대전신흥역DT점\t대전 동구 판암동 (판암2동) 600\t1100\t36.3190540\t127.4510500\t"):lines[1];
        assert lines[2].equals("대동현대셀프주유소 (HD현대오일뱅크)\t대전 동구, 대동\t570\t36.3301000\t127.4422000\t1779"):lines[2];
        assert lines[3].equals("탭 이름\t\t\t36.2000000\t127.2000000\t"):lines[3];
        assert NaviRows.rows("No reuslt found.\n",COLUMNS).isEmpty();
        assert NaviRows.metres("1.2 km")==1200&&NaviRows.metres("570 m")==570&&NaviRows.metres("far")==-1;
        StringBuilder many=new StringBuilder();
        for(int i=0;i<80;i++)many.append("Row: ").append(i).append(" Info_Name=곳").append(i).append(", Info_Address=a, Info_Distance=1 km, Info_Latitude=36.1, Info_Longitude=127.1, Info_Oilprice=0\n");
        assert NaviRows.rows(many.toString(),COLUMNS).split("\n").length==1+NaviRows.MAX_ROWS;
    }
}
