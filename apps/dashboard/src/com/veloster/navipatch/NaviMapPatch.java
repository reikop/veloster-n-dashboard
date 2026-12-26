package com.veloster.navipatch;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.jf.dexlib2.Opcode;
import org.jf.dexlib2.iface.ClassDef;
import org.jf.dexlib2.iface.Field;
import org.jf.dexlib2.iface.Method;
import org.jf.dexlib2.iface.MethodImplementation;
import org.jf.dexlib2.iface.instruction.Instruction;
import org.jf.dexlib2.iface.instruction.OneRegisterInstruction;
import org.jf.dexlib2.iface.instruction.ReferenceInstruction;
import org.jf.dexlib2.iface.instruction.formats.Instruction35c;
import org.jf.dexlib2.iface.instruction.formats.Instruction3rc;
import org.jf.dexlib2.iface.instruction.formats.Instruction11n;
import org.jf.dexlib2.iface.value.IntEncodedValue;
import org.jf.dexlib2.immutable.ImmutableMethod;
import org.jf.dexlib2.immutable.ImmutableMethodImplementation;
import org.jf.dexlib2.immutable.ImmutableMethodParameter;
import org.jf.dexlib2.immutable.instruction.ImmutableInstruction11x;
import org.jf.dexlib2.immutable.instruction.ImmutableInstruction22c;
import org.jf.dexlib2.immutable.instruction.ImmutableInstruction35c;
import org.jf.dexlib2.immutable.reference.ImmutableFieldReference;
import org.jf.dexlib2.immutable.reference.ImmutableMethodReference;

/** Optional v4 addition. Replace two calls in place, never move branches, monitor exits or catch blocks. */
final class NaviMapPatch {
    static final String GL = "Lcom/mnsoft/navi/NaviGLThread;", PACE = "Lcom/mnsoft/navi/VnMapPace;";
    private static final String MANAGER = "Lcom/mnsoft/navi/NaviGLManager;", CFG = "Lcom/mnsoft/navi/util/NaviConfig;";
    private static final String APP = "Lcom/mnsoft/navi/NaviApp;", GAP = "vnDrawInterval";
    private static final ImmutableMethodReference CLOCK = ref("Ljava/lang/System;", "currentTimeMillis", "J");
    private static final ImmutableMethodReference DRAW = ref(NaviPatcher.NATIVE, "nativeDrawInterval", "I");
    private static final ImmutableMethodReference FINISH = ref(PACE, "finish", "J", "J");
    private static final ImmutableMethodReference INTERVAL = ref(PACE, "interval", "I", "I","Z","Z","I","I");

    private NaviMapPatch() {}

    static ImmutableMethodReference ref(String cls, String name, String result, String... params) {
        return new ImmutableMethodReference(cls, name, Arrays.asList(params), result);
    }
    private static boolean call(Instruction i, Opcode op, ImmutableMethodReference ref) {
        return i.getOpcode() == op && ref.equals(((ReferenceInstruction)i).getReference());
    }
    private static boolean exports(ClassDef c, ImmutableMethodReference target) {
        for (Method m : c.getDirectMethods()) if (target.equals(m) && (m.getAccessFlags() & 9) == 9) return true;
        return false;
    }
    private static boolean fullMap(ClassDef c) {
        for (Method m : c.getVirtualMethods()) {
            if (!ref(APP,"onResume","V").equals(m) || m.getImplementation() == null) continue;
            Instruction prev = null;
            for (Instruction i : m.getImplementation().getInstructions()) {
                if (call(i, Opcode.INVOKE_STATIC, ref(MANAGER,"setIsHomeWidget","V","I")) &&
                        prev instanceof Instruction11n && ((Instruction11n)prev).getNarrowLiteral() == 2 &&
                        ((Instruction11n)prev).getRegisterA() == ((Instruction35c)i).getRegisterC()) return true;
                prev = i;
            }
        }
        return false;
    }
    static boolean available(Iterable<? extends ClassDef> stock, Iterable<? extends ClassDef> bridge) {
        boolean helper = false, ready = false, widget = false, map = false, nativeCall = false, config = false;
        for (ClassDef c : bridge) if (PACE.equals(c.getType())) helper = exports(c, FINISH) && exports(c, INTERVAL);
        if (!helper) return false;
        for (ClassDef c : stock) {
            String type = c.getType();
            if (PACE.equals(type)) return false;
            if (GL.equals(type)) {
                if (!exports(c, ref(GL,"getIsWindowSurfaceAlreadyCreated","Z"))) return false;
                int fields = 0;
                for (Field f : c.getInstanceFields()) {
                    if ("Z".equals(f.getType()) && "mPaused".equals(f.getName())) fields |= 1;
                    if ("Z".equals(f.getType()) && "mWindowSurfaceCreated".equals(f.getName())) fields |= 2;
                    if ("I".equals(f.getType()) && "currentSurfaceState".equals(f.getName())) fields |= 4;
                }
                ready = fields == 7;
            }
            if (NaviPatcher.NATIVE.equals(type)) nativeCall = exports(c, DRAW);
            if (MANAGER.equals(type)) widget = exports(c, ref(MANAGER,"getIsHomeWidget","I"));
            if (APP.equals(type)) map = fullMap(c);
            if (CFG.equals(type)) {
                for (Field f : c.getStaticFields()) if ("NAVI_RENDER_MAPVIEW".equals(f.getName())
                        && f.getInitialValue() instanceof IntEncodedValue
                        && ((IntEncodedValue)f.getInitialValue()).getValue() == 1) config = true;
                for (String getter : new String[]{"getRearViewState","isEmergencyCallStatus","getFirstLoadingState","getVRRouteAllLoadingState"})
                    if (!exports(c, ref(CFG,getter,"Z"))) return false;
            }
        }
        return ready && widget && map && nativeCall && config;
    }

    private static List<Instruction> body(Method m) {
        List<Instruction> list = new ArrayList<Instruction>();
        for (Instruction i : m.getImplementation().getInstructions()) list.add(i);
        return list;
    }
    private static Method replace(Method m, List<Instruction> code) {
        MethodImplementation impl = m.getImplementation();
        return new ImmutableMethod(GL, m.getName(), m.getParameters(), m.getReturnType(), m.getAccessFlags(),
                m.getAnnotations(), m.getHiddenApiRestrictions(),
                new ImmutableMethodImplementation(impl.getRegisterCount(), code, impl.getTryBlocks(), impl.getDebugItems()));
    }

    static boolean apply(List<Method> methods) {
        int loop = -1, wait = -1;
        for (int n = 0; n < methods.size(); n++) {
            Method m = methods.get(n);
            if (GAP.equals(m.getName())) return false;
            if (m.getImplementation() == null || (m.getAccessFlags() & 10) != 2) continue;
            if (ref(GL,"guardedRun","V").equals(m)) loop = n;
            if (ref(GL,"waitThreadGap","V","I").equals(m)) wait = n;
        }
        if (loop < 0 || wait < 0) return false;
        Method run = methods.get(loop), gap = methods.get(wait);
        List<Instruction> frames = body(run), pause = body(gap);
        // The wait is still the factory's wait(J), with its original lock and interrupt semantics.
        if (pause.size() != 5 || !call(pause.get(0), Opcode.INVOKE_STATIC, DRAW)
                || pause.get(1).getOpcode() != Opcode.MOVE_RESULT || pause.get(2).getOpcode() != Opcode.INT_TO_LONG
                || !call(pause.get(3), Opcode.INVOKE_VIRTUAL, ref("Ljava/lang/Object;","wait","V","J"))
                || pause.get(4).getOpcode() != Opcode.RETURN_VOID) return false;
        int receiver = gap.getImplementation().getRegisterCount() - 2;
        if (receiver < 2 || receiver > 14 || ((Instruction35c)pause.get(3)).getRegisterC() != receiver) return false;
        int after = -1, start = -1, mode = -1, waits = 0;
        for (int i = 0; i < frames.size(); i++) {
            Instruction ins = frames.get(i);
            if (call(ins, Opcode.INVOKE_DIRECT_RANGE, ref(GL,"render","I"))) {
                if (after != -1 || i < 2 || i + 3 >= frames.size()
                        || ((Instruction3rc)ins).getStartRegister() != run.getImplementation().getRegisterCount() - 1
                        || !call(frames.get(i-2), Opcode.INVOKE_STATIC, CLOCK)
                        || frames.get(i-1).getOpcode() != Opcode.MOVE_RESULT_WIDE
                        || frames.get(i+1).getOpcode() != Opcode.MOVE_RESULT
                        || !call(frames.get(i+2), Opcode.INVOKE_STATIC, CLOCK)
                        || frames.get(i+3).getOpcode() != Opcode.MOVE_RESULT_WIDE) return false;
                start = ((OneRegisterInstruction)frames.get(i-1)).getRegisterA();
                mode = ((OneRegisterInstruction)frames.get(i+1)).getRegisterA();
                if (start > 14 || mode == start || mode == start + 1) return false;
                after = i + 2;
            }
            if (call(ins, Opcode.INVOKE_DIRECT, ref(GL,"waitThreadGap","V","I"))) {
                if (after < 0 || ((Instruction35c)ins).getRegisterD() != mode) return false;
                waits++;
            }
        }
        if (after < 0 || waits != 1) return false;
        frames.set(after, new ImmutableInstruction35c(Opcode.INVOKE_STATIC,2,start,start+1,0,0,0,FINISH));
        pause.set(0, new ImmutableInstruction35c(Opcode.INVOKE_DIRECT,2,receiver,receiver+1,0,0,0,ref(GL,GAP,"I","I")));
        methods.set(loop, replace(run, frames));
        methods.set(wait, replace(gap, pause));
        methods.add(intervalMethod());
        return true;
    }

    private static Method intervalMethod() {
        // v4 is this, v5 is render mode. Read private surface state in its declaring class.
        List<Instruction> code = Arrays.<Instruction>asList(
            new ImmutableInstruction35c(Opcode.INVOKE_STATIC,0,0,0,0,0,0,DRAW),
            new ImmutableInstruction11x(Opcode.MOVE_RESULT,0),
            new ImmutableInstruction22c(Opcode.IGET_BOOLEAN,1,4,new ImmutableFieldReference(GL,"mPaused","Z")),
            new ImmutableInstruction22c(Opcode.IGET_BOOLEAN,2,4,new ImmutableFieldReference(GL,"mWindowSurfaceCreated","Z")),
            new ImmutableInstruction22c(Opcode.IGET,3,4,new ImmutableFieldReference(GL,"currentSurfaceState","I")),
            new ImmutableInstruction35c(Opcode.INVOKE_STATIC,5,0,1,2,3,5,INTERVAL),
            new ImmutableInstruction11x(Opcode.MOVE_RESULT,0),
            new ImmutableInstruction11x(Opcode.RETURN,0));
        return new ImmutableMethod(GL,GAP,Collections.singletonList(new ImmutableMethodParameter("I",null,null)),
                "I",2,null,null,new ImmutableMethodImplementation(6,code,null,null));
    }
}
