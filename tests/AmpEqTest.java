package com.veloster.vehicle;

import java.util.Arrays;

public final class AmpEqTest {
    private static final class Port implements AmpEq.Port {
        volatile boolean enabled;
        volatile int writes;
        volatile int[] draft=new int[10];
        final int[] saved={2,1,2,1,2,1,2,1,2,1};
        public AmpEq.State exchange(int[] edit,String action){
            if(edit!=null){
                writes++;
                if(action!=null)enabled="on".equals(action);
                draft=edit;
            }
            return new AmpEq.State(draft,saved,enabled?EqCurve.ACTIVE:EqCurve.OFF,5,enabled);
        }
    }
    private static void await(AmpEq eq,int code)throws Exception{
        for(int i=0;i<400&&(eq.state()==null||eq.state().code!=code);i++)Thread.sleep(5);
        assert eq.state()!=null&&eq.state().code==code;
    }
    public static void main(String[] args)throws Exception{
        assert "BT 5".equals(new AmpEq.State(new int[10],null,EqCurve.ACTIVE,5,true,13).output());
        assert "MIX 5".equals(new AmpEq.State(new int[10],null,EqCurve.ACTIVE,5,true,0).output());
        assert "EDIT".equals(new AmpEq.State(new int[10],null,EqCurve.ACTIVE,5,false,15).output());
        Port port=new Port();
        AmpEq eq=new AmpEq(port);
        try{
            eq.show(true);await(eq,EqCurve.OFF);
            assert port.writes==0;
            eq.preset(1);
            for(int i=0;i<100&&port.writes==0;i++)Thread.sleep(5);
            assert !port.enabled;
            eq.button(0);await(eq,EqCurve.ACTIVE);
            assert port.enabled&&Arrays.equals(port.draft,EqCurve.PRESETS[1]);
            for(int i=0;i<10;i++)eq.level(i,i-5);
            await(eq,EqCurve.ACTIVE);
            for(int i=0;i<10;i++)assert port.draft[i]==i-5;
            assert eq.state().output().equals("5 BAND");
            eq.preset(4);eq.button(2);await(eq,EqCurve.ACTIVE);
            assert Arrays.equals(port.saved,port.draft);
            eq.button(1);await(eq,EqCurve.ACTIVE);
            assert Arrays.equals(port.draft,new int[10]);
            eq.button(0);eq.show(false);
            for(int i=0;i<200&&port.enabled;i++)Thread.sleep(5);
            assert !port.enabled;
        }finally{eq.show(false);}
    }
}
