package com.veloster.dashboard;

/** Factory N mode app values (ControllerMap, PDCANValueMap ids) and the refusals before sending. */
final class NCustomCheck {
    static void run(){
        // engine, exhaust, suspension, steering, e-LSD, ESC, rev, DCT, creep -> controller ids
        assert java.util.Arrays.equals(NCustom.TYPE,new int[]{0,7,1,2,5,6,4,9,10});
        assert NCustom.raw(0,2)==3&&NCustom.raw(4,1)==1&&NCustom.raw(5,2)==2;
        assert NCustom.raw(6,2)==3&&NCustom.raw(6,3)==2;      // rev matching: SPORT+ 3, OFF 2
        assert NCustom.raw(8,0)==-1&&NCustom.raw(4,2)==-1;   // creep is never sent; e-LSD has two choices
        // A 6MT car: rev matching reported, DCT and creep absent (0x0F).
        byte[] mt={1,1,0,1,0,1,0,3,0,15,15};
        byte[] ok=new byte[11];
        assert NCustom.refuse(6,3,false,mt,ok)==null;
        assert "ABSENT".equals(NCustom.refuse(7,1,false,mt,ok));
        assert "CONFIRM".equals(NCustom.refuse(5,2,false,mt,ok));
        assert NCustom.refuse(5,2,true,mt,ok)==null;
        byte[] faults=new byte[11];faults[2]=2;
        assert "FAULT".equals(NCustom.refuse(3,1,false,mt,faults));
        faults[2]=0;faults[0]=2;
        assert NCustom.refuse(0,1,false,mt,faults)==null;    // engine faults only on 1
        assert NCustom.applied(1,2,mt)&&!NCustom.applied(1,0,mt);
        assert "ABSENT".equals(NCustom.refuse(1,1,false,new byte[]{0},ok));
        System.out.println("PASS N CUSTOM values, presence, faults and ESC OFF confirmation");
    }
}
