package com.veloster.vehicle;

import java.util.HashMap;

/** The OEM database returns rows in database order. Only the playback IDs give the play order. */
final class AmpQueue {
    static final int BATCH=64;
    final long[] ids; // Null for the USB title index, which has no playback order.
    final String[] titles;
    final int current;
    final boolean complete;
    AmpQueue(long[] ids,String[] titles,String title){
        this.ids=ids;
        this.titles=titles;
        int found=-1;
        boolean missing=false;
        for(int i=0;i<titles.length;i++){
            if(titles[i]==null)missing=true;
            else if(titles[i].equals(title))found=found==-1?i:-2;
        }
        complete=!missing;
        current=found>=0&&complete?found:-1;
    }
    static String clean(String title){
        if(title==null)return null;
        String name=title.trim();
        if(name.isEmpty())return null;
        return name.length()>256?name.substring(0,256):name;
    }
    // Apply IDs in playback order, including repeats. A missing DB row keeps its slot.
    static int append(long[] ids,String[] titles,int start,int size,HashMap<Long,String> names){
        int matches=0;
        for(int i=start;i<start+size;i++){
            titles[i]=names.get(ids[i]);
            if(titles[i]!=null)matches++;
        }
        return matches;
    }

    // Read only item 3 (media group), with fields 0 (persistent ID) and 1 (title).
    private static Object value(Object object,String getter)throws Exception{
        return object.getClass().getMethod(getter).invoke(object);
    }
    private static Object[] items(Object group)throws Exception{
        int count=(Integer)value(group,"getItemCnt");
        if(count<0||count>BATCH+8)throw new IllegalArgumentException();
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
                    names.put(id[0],clean(title[0]));
            }
        }
    }
}
