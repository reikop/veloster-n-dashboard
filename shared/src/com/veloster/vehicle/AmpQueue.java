package com.veloster.vehicle;

import java.util.HashMap;

/** The OEM database returns rows in database order. Only the playback IDs give the play order. */
final class AmpQueue {
    static final int LIMIT=256, DISPLAY=8;
    static final String[] EMPTY=new String[0];

    static String[] following(String title,long[] ids,HashMap<Long,String> names){
        if(ids==null||ids.length>LIMIT||title==null||title.length()==0)return null;
        int current=-1;
        for(int i=0;i<ids.length;i++){
            String name=names.get(ids[i]);
            if(name==null||name.length()==0)return null;
            if(title.equals(name)){
                if(current>=0)return null;
                current=i;
            }
        }
        if(current<0)return null;
        String[] result=new String[Math.min(DISPLAY,ids.length-current-1)];
        for(int i=0;i<result.length;i++)result[i]=names.get(ids[current+1+i]);
        return result;
    }

    // Read only item 3 (media group), with fields 0 (persistent ID) and 1 (title).
    private static Object value(Object object,String getter)throws Exception{
        return object.getClass().getMethod(getter).invoke(object);
    }
    private static Object[] items(Object group)throws Exception{
        int count=(Integer)value(group,"getItemCnt");
        if(count<0||count>LIMIT+8)throw new IllegalArgumentException();
        Object[] items=new Object[count];
        java.lang.reflect.Method get=group.getClass().getMethod("getObjItem",Integer.TYPE);
        for(int i=0;i<count;i++)items[i]=get.invoke(group,i);
        return items;
    }
    static void collect(Object message,HashMap<Long,String> names)throws Exception{
        for(Object entry:items(value(message,"getItemGroup"))){
            if((Integer)value(entry,"getItemId")!=3)continue;
            for(Object row:(Object[])value(entry,"getItemGroupArray")){
                long[] id=null;
                String[] title=null;
                for(Object cell:items(row)){
                    int column=(Integer)value(cell,"getItemId");
                    if(column==0)id=(long[])value(cell,"getItemLongArray");
                    if(column==1)title=(String[])value(cell,"getItemStringArray");
                }
                if(id!=null&&id.length==1&&title!=null&&title.length==1&&title[0]!=null)
                    names.put(id[0],title[0].trim());
            }
        }
    }
}
