package com.veloster.vehicle;

import java.util.Arrays;
import java.util.HashMap;

public final class DragBoardTest {
    static final class Memory implements DriveBoard.Store {
        final HashMap<String,String> values=new HashMap<String,String>();
        public String read(String key){return values.get(key);}
        public void write(String key,String value){values.put(key,value);}
    }
    public static void main(String[] args){
        DragTrace t=new DragTrace();
        t.reset();
        Memory memory=new Memory();
        DragBoard b=new DragBoard();
        b.attach(memory);
        float x=Float.NaN;
        float[] full={.205f,3.110f,6.220f,9.870f,129};
        b.finish(full,true,true,t);
        b.finish(full,false,false,t);
        b.finish(new float[]{.11f,x,x,x,x},false,true,t);
        b.finish(new float[]{-.01f,1,2,3,4},false,true,t);
        assert !b.pending()&&b.best(0)==-1;
        b.finish(new float[]{0,3.45f,x,x,x},false,true,t);
        int[] snapshot=b.local();
        assert Arrays.equals(snapshot,new int[]{0,3450,-1,-1,-1})&&b.pending();
        b.finish(full,false,true,t);
        b.received(new DriveBoard.Board(5),snapshot);
        assert b.pending()&&b.board()==null;
        b.finish(new float[]{.301f,3.24f,6.12f,9.910f,132},false,true,t);
        int[] expected={0,3110,6120,9870,132};
        assert Arrays.equals(expected,b.local());
        b.received(new DriveBoard.Board(5),b.local());
        b.finish(full,false,true,t);
        assert !b.pending();
        b=new DragBoard();b.attach(memory);
        assert !b.pending()&&Arrays.equals(expected,b.local());
        assert b.run(1).startsWith("205,3110,6220,9870,129,");
        assert b.run(2).startsWith("301,3240,6120,9910,132,");
        assert !memory.values.containsKey("drive.hangye_ab");
    }
}
