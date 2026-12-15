package com.veloster.dashboard;

final class OdometerCheck {
    public static final class Example {
        static float result;
        static String number;
        public String getVIN(){return number;}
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
        String seed=String.format("%064x",1234),other=String.format("%064x",1235);
        String unit=VehicleIdentity.query(Denied.class,String.class,null,seed);
        assert unit.matches("UNIT [0-9a-f]{32}");
        assert VehicleIdentity.query(Older.class,String.class,null,seed).equals(unit);
        for(String bad:new String[]{null,"","Unknown VIN","00000000000000000","IIIIIIIIIIIIIIIII","12345678901234567"}){
            Example.number=bad;
            assert VehicleIdentity.query(Example.class,String.class,"test",seed).equals(unit);
        }
        Example.number="TESTCAR1234567890";
        String car=VehicleIdentity.query(Example.class,String.class,"test",seed);
        assert car.matches("CAR [0-9a-f]{32}")&&!car.contains(Example.number);
        assert car.equals(VehicleIdentity.query(Example.class,String.class,"test",seed));
        assert !car.equals(VehicleIdentity.query(Example.class,String.class,"test",other));
        Example.number="TESTCAR1234567891";
        assert !car.equals(VehicleIdentity.query(Example.class,String.class,"test",seed));
        assert VehicleIdentity.query(Example.class,String.class,"test","").equals("UNAVAILABLE");
        System.out.println("OK: optional OEM odometer getter, km unit, missing, invalid and denied results");
    }
}
