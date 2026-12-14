package com.veloster.dashboard;

final class OdometerCheck {
    public static final class Example {
        static float result;
        public static Example getDefaultAdapter(String s){return s==null?null:new Example();}
        public float getOdometer(byte unit){assert unit==1;return result;}
    }
    public static final class Older {
        public static Older getDefaultAdapter(){return new Older();}
        public float getOdometer(byte unit){assert unit==1;return 42123.8f;}
    }
    public static final class Denied {
        public static Denied getDefaultAdapter(){throw new SecurityException();}
    }
    static void run(){
        assert Odometer.read(null).equals("UNAVAILABLE");
        assert Odometer.query(Example.class,String.class,null).equals("UNAVAILABLE");
        assert Odometer.query(Denied.class,String.class,null).equals("UNAVAILABLE");
        assert Odometer.query(Older.class,String.class,null).equals("42123");
        for(float value:new float[]{0,-1,Float.NaN,Float.POSITIVE_INFINITY,1000000,16777215}){
            Example.result=value;
            assert Odometer.query(Example.class,String.class,"test").equals("NO_VALUE");
        }
        Example.result=35200.4f;
        assert Odometer.query(Example.class,String.class,"test").equals("35200");
        System.out.println("OK: optional OEM odometer getter, km unit, missing, invalid and denied results");
    }
}
