package com.veloster.dashboard;

import java.util.Locale;

/** 내비 검색 without Android: the keyword check and the reading of the navigation's result lines (NaviSearch). */
final class NaviRows {
    interface Finder { String find(String keyword); }
    static final int MAX_ROWS=50,MAX_KEYWORD=60;
    private NaviRows(){}
    static boolean keyword(String q){
        if(q==null||q.isEmpty()||q.length()>MAX_KEYWORD||!q.equals(q.trim()))return false;
        for(int i=0;i<q.length();i++){
            char c=q.charAt(i);
            if(Character.isISOControl(c)||Character.getType(c)==Character.FORMAT||c==0x2028||c==0x2029)return false;
        }
        return true;
    }
    /** `content query` lines ("Row: 0 Info_Name=…, Info_Address=…, …") to the phone's tab lines; others are dropped. */
    static String rows(String out,String[] COLUMNS){
        StringBuilder b=new StringBuilder();
        int count=0;
        for(String line:out.split("\n")){
            if(count>=MAX_ROWS)break;
            if(!line.startsWith("Row: "))continue;
            String[] v=fields(line,COLUMNS);
            if(v==null)continue;
            String name=clean(v[0],100),addr=clean(v[1],160);
            String lat=coordinate(v[3],33,39),lon=coordinate(v[4],124,132);
            if(name.isEmpty()||lat==null||lon==null)continue;
            int metres=metres(v[2]);
            String fuel=v[5].matches("[1-9][0-9]{2,4}")?v[5]:"";
            b.append('\n').append(name).append('\t').append(addr).append('\t').append(metres<0?"":String.valueOf(metres))
             .append('\t').append(lat).append('\t').append(lon).append('\t').append(fuel);
            count++;
        }
        return b.toString();
    }
    /** The values of COLUMNS in order, cut at each ", Info_X=" (names and addresses may hold commas). */
    static String[] fields(String line,String[] COLUMNS){
        String[] v=new String[COLUMNS.length];
        int at=line.indexOf(COLUMNS[0]+"=");
        if(at<0)return null;
        at+=COLUMNS[0].length()+1;
        for(int i=0;i<COLUMNS.length;i++){
            int end=i+1<COLUMNS.length?line.indexOf(", "+COLUMNS[i+1]+"=",at):line.length();
            if(end<0)return null;
            v[i]=line.substring(at,end).trim();
            if(i+1<COLUMNS.length)at=end+2+COLUMNS[i+1].length()+1;
        }
        return v;
    }
    private static String clean(String s,int max){
        if("NULL".equals(s))return "";
        StringBuilder b=new StringBuilder();
        for(int i=0;i<s.length();i++){
            char c=s.charAt(i);
            b.append(Character.isISOControl(c)||Character.getType(c)==Character.FORMAT||c==0x2028||c==0x2029?' ':c);
        }
        String t=b.toString().replaceAll("\\s+"," ").trim();
        return t.length()>max?t.substring(0,max).trim():t;
    }
    private static String coordinate(String s,int min,int max){
        if(!s.matches("[1-9][0-9]{1,2}(\\.[0-9]{1,10})?"))return null;
        double d=Double.parseDouble(s);
        return d>=min&&d<=max?String.format(Locale.US,"%.7f",d):null;
    }
    /** "570 m", "1.1 km" → metres; -1 when unreadable. */
    static int metres(String s){
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("([0-9]+(?:\\.[0-9]+)?)\\s*(km|m)").matcher(s.toLowerCase(Locale.US));
        if(!m.matches())return -1;
        double v=Double.parseDouble(m.group(1));
        return (int)Math.round(m.group(2).equals("km")?v*1000:v);
    }
}
