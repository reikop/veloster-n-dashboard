package com.veloster.dashboard;

/** Optional stock telematics getter. No diagnostics, writes or mileage history.
 * A plausible value may still be cached. The phone asks the owner to compare it. */
final class Odometer {
    private static final byte KM=1;
    static final String ADAPTER="com.hkmc.telematics.hscan.tm_interface.TM_HSCANAdapter";
    static String read(Object context){
        try{
            return query(Class.forName(ADAPTER),Class.forName("android.content.Context"),context);
        }catch(ClassNotFoundException|RuntimeException|LinkageError absent){return "UNAVAILABLE";}
    }
    static Object adapter(Class<?> type,Class<?> contextType,Object context)throws Exception{
        try{
            return type.getMethod("getDefaultAdapter",contextType).invoke(null,context);
        }catch(NoSuchMethodException older){
            return type.getMethod("getDefaultAdapter").invoke(null);
        }
    }
    static String query(Class<?> type,Class<?> contextType,Object context){
        try{
            Object adapter=adapter(type,contextType,context);
            if(adapter==null)return "UNAVAILABLE";
            Object raw=type.getMethod("getOdometer",Byte.TYPE).invoke(adapter,KM);
            if(!(raw instanceof Float))return "UNAVAILABLE";
            float km=(Float)raw;
            if(!(km>=1f && km<1000000f))return "NO_VALUE";
            // The cluster shows completed km. Do not round up to the next km.
            return Integer.toString((int)km);
        }catch(Exception e){return "UNAVAILABLE";}
        catch(LinkageError missing){return "UNAVAILABLE";}
    }
}
