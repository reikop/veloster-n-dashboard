package com.veloster.navipatch;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.jf.dexlib2.Opcode;
import org.jf.dexlib2.iface.Method;
import org.jf.dexlib2.iface.instruction.Instruction;
import org.jf.dexlib2.immutable.*;
import org.jf.dexlib2.immutable.instruction.*;
import org.jf.dexlib2.immutable.reference.ImmutableMethodReference;
import org.jf.dexlib2.dexbacked.DexBackedDexFile;
import org.jf.dexlib2.Opcodes;

public final class NaviMapPatchTest {
    private static final String GL=NaviMapPatch.GL;
    private static ImmutableMethodReference ref(String cls,String name,String type,String... args) {
        return NaviMapPatch.ref(cls,name,type,args);
    }
    private static Instruction call(ImmutableMethodReference method) {
        return new ImmutableInstruction35c(Opcode.INVOKE_STATIC,0,0,0,0,0,0,method);
    }
    private static ImmutableMethod method(String name,int regs,List<Instruction> body,boolean wait) {
        List<ImmutableMethodParameter> params = wait ? Collections.singletonList(new ImmutableMethodParameter("I",null,null))
                : Collections.<ImmutableMethodParameter>emptyList();
        return new ImmutableMethod(GL,name,params,"V",2,null,null,new ImmutableMethodImplementation(regs,body,null,null));
    }
    private static int units(Method method) {
        int total=0;
        for(Instruction i:method.getImplementation().getInstructions())total+=i.getCodeUnits();
        return total;
    }
    public static void main(String[] args) throws Exception {
        Instruction now=call(ref("Ljava/lang/System;","currentTimeMillis","J"));
        List<Instruction> frames=Arrays.<Instruction>asList(now,new ImmutableInstruction11x(Opcode.MOVE_RESULT_WIDE,8),
            new ImmutableInstruction3rc(Opcode.INVOKE_DIRECT_RANGE,18,1,ref(GL,"render","I")),
            new ImmutableInstruction11x(Opcode.MOVE_RESULT,10),now,new ImmutableInstruction11x(Opcode.MOVE_RESULT_WIDE,4),
            new ImmutableInstruction35c(Opcode.INVOKE_DIRECT,2,0,10,0,0,0,ref(GL,"waitThreadGap","V","I")),
            new ImmutableInstruction10x(Opcode.RETURN_VOID));
        List<Instruction> wait=Arrays.<Instruction>asList(call(ref(NaviPatcher.NATIVE,"nativeDrawInterval","I")),
            new ImmutableInstruction11x(Opcode.MOVE_RESULT,0),new ImmutableInstruction12x(Opcode.INT_TO_LONG,0,0),
            new ImmutableInstruction35c(Opcode.INVOKE_VIRTUAL,3,2,0,1,0,0,ref("Ljava/lang/Object;","wait","V","J")),
            new ImmutableInstruction10x(Opcode.RETURN_VOID));
        Method loop=method("guardedRun",19,frames,false),gap=method("waitThreadGap",4,wait,true);
        List<Method> pair=new ArrayList<Method>(Arrays.asList(loop,gap));
        for (int i=0;i<7;i++) {
            List<Instruction> changed=new ArrayList<Instruction>(frames);
            changed.set(i,new ImmutableInstruction10x(Opcode.NOP));
            Method other=method("guardedRun",19,changed,false);
            List<Method> unexpected=new ArrayList<Method>(Arrays.asList(other,gap));
            assert !NaviMapPatch.apply(unexpected) && unexpected.get(0)==other && unexpected.get(1)==gap;
        }
        assert !NaviMapPatch.apply(Arrays.asList(loop,method("waitThreadGap",4,wait.subList(0,4),true)));
        assert NaviMapPatch.apply(pair) && pair.size()==3;
        assert units(loop)==units(pair.get(0)) && units(gap)==units(pair.get(1));
        assert !NaviMapPatch.apply(pair);
        byte[] dex=NaviPatchTest.dex(Collections.singletonList(new ImmutableClassDef(GL,1,"Ljava/lang/Object;",null,null,null,null,null,pair,null)));
        assert NaviPatcher.hasMapPace(dex);
        DexBackedDexFile out=new DexBackedDexFile(Opcodes.forApi(17),dex);
        assert !NaviMapPatch.available(out.getClasses(),out.getClasses());
        System.out.println("PASS: map patch layout, round trip, absent hooks and duplicate refusal");
    }
}
