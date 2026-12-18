package com.veloster.navipatch;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.jf.dexlib2.DexFileFactory;
import org.jf.dexlib2.Opcode;
import org.jf.dexlib2.Opcodes;
import org.jf.dexlib2.VersionMap;
import org.jf.dexlib2.analysis.AnalyzedInstruction;
import org.jf.dexlib2.analysis.ClassPath;
import org.jf.dexlib2.analysis.ClassPathResolver;
import org.jf.dexlib2.analysis.InlineMethodResolver;
import org.jf.dexlib2.analysis.MethodAnalyzer;
import org.jf.dexlib2.analysis.RegisterType;
import org.jf.dexlib2.analysis.UnresolvedOdexInstruction;
import org.jf.dexlib2.dexbacked.DexBackedDexFile;
import org.jf.dexlib2.dexbacked.DexBackedOdexFile;
import org.jf.dexlib2.iface.ClassDef;
import org.jf.dexlib2.iface.ExceptionHandler;
import org.jf.dexlib2.iface.Method;
import org.jf.dexlib2.iface.MethodImplementation;
import org.jf.dexlib2.iface.MultiDexContainer;
import org.jf.dexlib2.iface.TryBlock;
import org.jf.dexlib2.iface.instruction.Instruction;
import org.jf.dexlib2.iface.instruction.OffsetInstruction;
import org.jf.dexlib2.iface.instruction.ReferenceInstruction;
import org.jf.dexlib2.iface.reference.MethodReference;
import org.jf.dexlib2.immutable.ImmutableClassDef;
import org.jf.dexlib2.immutable.ImmutableMethod;
import org.jf.dexlib2.immutable.ImmutableMethodImplementation;
import org.jf.dexlib2.immutable.instruction.ImmutableInstruction10x;
import org.jf.dexlib2.immutable.instruction.ImmutableInstruction11x;
import org.jf.dexlib2.immutable.instruction.ImmutableInstruction20t;
import org.jf.dexlib2.writer.io.MemoryDataStore;
import org.jf.dexlib2.writer.pool.DexPool;

/**
 * Bluetooth internet sharing (PAN) for the head unit's own factory Bluetooth app (com.android.bluetooth), made on the
 * car so no factory code is distributed. The factory build has the PAN profile but switched off by two bool resources
 * (profile_supported_pan also enables PanService in the manifest). Those two go to true, and one branch is repaired:
 * when stopping reverse tethering throws, handlePanDeviceStateChange logs and returns without recording DISCONNECTED,
 * so the next connection to the phone never starts (seen on the car, 2026-12-14). The repair sends that path to the
 * same state update the successful stop takes. No instruction is added or removed.
 */
public final class BluetoothPatcher {
    /** Bumped when the change to the factory Bluetooth changes. */
    public static final int VERSION = 1;
    static final String[] BOOLS = {"profile_supported_pan", "profile_default_start_pan"};
    static final String PAN = "Lcom/android/bluetooth/pan/PanService;", STATE = "handlePanDeviceStateChange",
        NMS = "Landroid/os/INetworkManagementService;", LOG = "Landroid/util/Log;";

    private BluetoothPatcher() {}

    /** The resources with PAN switched on. */
    public static byte[] resources(byte[] arsc) throws IOException {
        Map<String, Integer> counts = new java.util.HashMap<String, Integer>();
        return ArscBools.enable(arsc, BOOLS, counts);
    }

    /** code: /system/app/Bluetooth.odex (deodexed against frameworkDirs), or a plain classes.dex. */
    public static NaviPatcher.Result patch(File code, List<String> frameworkDirs, NaviPatcher.Log log) throws IOException {
        Opcodes opcodes = Opcodes.forApi(NaviPatcher.API);
        MultiDexContainer<? extends DexBackedDexFile> container = DexFileFactory.loadDexContainer(code, opcodes);
        List<String> names = container.getDexEntryNames();
        if (names.size() != 1) throw new NaviPatcher.Refused("expected one dex in " + code + ", found " + names.size());
        MultiDexContainer.DexEntry<? extends DexBackedDexFile> entry = container.getEntry(names.get(0));
        DexBackedDexFile dex = entry.getDexFile();
        ClassPath classPath = null;
        InlineMethodResolver inline = null;
        if (dex instanceof DexBackedOdexFile) {
            ClassPathResolver resolver = new ClassPathResolver(frameworkDirs, Collections.<String>emptyList(), entry);
            classPath = new ClassPath(resolver.getResolvedClassProviders(), false, VersionMap.mapApiToArtVersion(NaviPatcher.API));
            inline = InlineMethodResolver.createInlineMethodResolver(((DexBackedOdexFile) dex).getOdexVersion());
        }
        log.progress(15);
        return rewrite(dex.getClasses(), classPath, inline, log);
    }

    static NaviPatcher.Result rewrite(Iterable<? extends ClassDef> input, ClassPath classPath, InlineMethodResolver inline, NaviPatcher.Log log)
            throws IOException {
        DexPool pool = new DexPool(Opcodes.forApi(NaviPatcher.API));
        int classes = 0, deodexed = 0, total = 0;
        List<String> fixed = new ArrayList<String>();
        for (ClassDef ignored : input) total++;
        for (ClassDef c : input) {
            if (total > 0 && classes % 8 == 0) log.progress(15 + 80 * classes / total);
            List<Method> direct = new ArrayList<Method>(), virtual = new ArrayList<Method>();
            int[] count = {0};
            for (Method m : c.getDirectMethods()) direct.add(classPath == null ? m : deodex(classPath, inline, m, count));
            for (Method m : c.getVirtualMethods()) virtual.add(classPath == null ? m : deodex(classPath, inline, m, count));
            deodexed += count[0];
            if (c.getType().equals(PAN)) {
                for (List<Method> list : java.util.Arrays.asList(direct, virtual))
                    for (int i = 0; i < list.size(); i++)
                        if (list.get(i).getName().equals(STATE)) { list.set(i, repair(list.get(i))); fixed.add(PAN + "->" + STATE); }
            }
            pool.internClass(new ImmutableClassDef(c.getType(), c.getAccessFlags() & 0xffff, c.getSuperclass(), c.getInterfaces(),
                    c.getSourceFile(), c.getAnnotations(), c.getStaticFields(), c.getInstanceFields(), direct, virtual));
            classes++;
        }
        if (fixed.size() != 1) throw new NaviPatcher.Refused("PanService." + STATE + " found " + fixed.size() + " times");
        MemoryDataStore out = new MemoryDataStore();
        log.progress(96);
        pool.writeTo(out);
        byte[] data = java.util.Arrays.copyOf(out.getData(), out.getSize());
        log.progress(100);
        log.line(classes + " classes, " + deodexed + " methods deodexed, " + data.length + " bytes");
        return new NaviPatcher.Result(data, classes, deodexed, Collections.unmodifiableList(fixed));
    }

    /**
     * NaviPatcher.deodex, except for an optimised instruction the analysis cannot resolve: one that is never reached
     * (the factory Bluetooth has a few after an always-taken branch) or whose object is always null. It becomes
     * `throw` padded with nops to the same size, as baksmali does: unreached code never runs, and on a null object
     * the original would have thrown too. Offsets, branches and try blocks stay where they are.
     */
    static Method deodex(ClassPath classPath, InlineMethodResolver inline, Method m, int[] count) throws NaviPatcher.Refused {
        MethodImplementation impl = m.getImplementation();
        if (impl == null) return m;
        boolean odexed = false;
        for (Instruction i : impl.getInstructions()) if (i.getOpcode().odexOnly()) odexed = true;
        if (!odexed) return m;
        MethodAnalyzer analyzer = new MethodAnalyzer(classPath, m, inline, false);
        if (analyzer.getAnalysisException() != null)
            throw new NaviPatcher.Refused("analysis failed in " + m.getDefiningClass() + "->" + m.getName() + ": " + analyzer.getAnalysisException().getMessage());
        List<Instruction> out = new ArrayList<Instruction>();
        List<? extends Instruction> before = new ArrayList<Instruction>(asList(impl.getInstructions()));
        List<AnalyzedInstruction> analyzed = analyzer.getAnalyzedInstructions();
        if (analyzed.size() != before.size()) throw new NaviPatcher.Refused("instruction count changed in " + m.getName());
        for (int k = 0; k < analyzed.size(); k++) {
            Instruction i = analyzed.get(k).getInstruction(), orig = before.get(k);
            if (i instanceof UnresolvedOdexInstruction) {   // the analysis found the object always null
                pad(out, ((UnresolvedOdexInstruction) i).objectRegisterNum, orig.getCodeUnits());
            } else if (i.getOpcode().odexOnly()) {
                // left as it was: the analysis found no type for its object, because it is never reached (Unknown)
                // or the object is always null (Null). Anything else is refused.
                int object = object(i);
                int category = object < 0 ? -1 : analyzed.get(k).getPreInstructionRegisterType(object).category;
                if (category != RegisterType.UNKNOWN && category != RegisterType.NULL)
                    throw new NaviPatcher.Refused("unresolved optimised instruction in " + m.getDefiningClass() + "->" + m.getName());
                pad(out, object, orig.getCodeUnits());
            } else {
                if (i.getCodeUnits() != orig.getCodeUnits()) throw new NaviPatcher.Refused("code size changed in " + m.getName());
                out.add(i);
            }
        }
        count[0]++;
        return new ImmutableMethod(m.getDefiningClass(), m.getName(), m.getParameters(), m.getReturnType(), m.getAccessFlags(),
                m.getAnnotations(), m.getHiddenApiRestrictions(),
                new ImmutableMethodImplementation(impl.getRegisterCount(), out, impl.getTryBlocks(), impl.getDebugItems()));
    }

    /** The object register of an optimised field access or virtual call; -1 for others. */
    static int object(Instruction i) {
        if (i instanceof org.jf.dexlib2.iface.instruction.formats.Instruction22cs) return ((org.jf.dexlib2.iface.instruction.formats.Instruction22cs) i).getRegisterB();
        if (i instanceof org.jf.dexlib2.iface.instruction.formats.Instruction35ms) return ((org.jf.dexlib2.iface.instruction.formats.Instruction35ms) i).getRegisterC();
        if (i instanceof org.jf.dexlib2.iface.instruction.formats.Instruction3rms) return ((org.jf.dexlib2.iface.instruction.formats.Instruction3rms) i).getStartRegister();
        return -1;
    }

    private static void pad(List<Instruction> out, int register, int units) throws NaviPatcher.Refused {
        if (register > 255 || units < 1) throw new NaviPatcher.Refused("cannot replace an unresolved instruction");
        out.add(new ImmutableInstruction11x(Opcode.THROW, register));
        for (int n = 1; n < units; n++) out.add(new ImmutableInstruction10x(Opcode.NOP));
    }

    private static <T> List<T> asList(Iterable<? extends T> items) {
        List<T> list = new ArrayList<T>();
        for (T t : items) list.add(t);
        return list;
    }

    /**
     * The one handler of the try block around stopReverseTethering(): Log.e, then a goto to return-void. That goto is
     * sent where the try block's own goto (after a successful stop) goes. Anything else is refused.
     */
    static Method repair(Method m) throws NaviPatcher.Refused {
        MethodImplementation impl = m.getImplementation();
        if (impl == null) throw new NaviPatcher.Refused(STATE + " has no code");
        List<Instruction> code = new ArrayList<Instruction>();
        List<Integer> pcs = new ArrayList<Integer>();
        int pc = 0;
        for (Instruction i : impl.getInstructions()) { code.add(i); pcs.add(pc); pc += i.getCodeUnits(); }
        int stop = -1;
        for (int i = 0; i < code.size(); i++) if (calls(code.get(i), NMS, "stopReverseTethering")) {
            if (stop >= 0) throw new NaviPatcher.Refused("stopReverseTethering called twice");
            stop = i;
        }
        if (stop < 0 || stop + 1 >= code.size()) throw new NaviPatcher.Refused("stopReverseTethering not found");
        int after = target(code.get(stop + 1), pcs.get(stop + 1));   // the successful stop continues here
        if (!pcs.contains(after)) throw new NaviPatcher.Refused("the stop's goto lands inside an instruction");
        int handler = -1;
        for (TryBlock<? extends ExceptionHandler> t : impl.getTryBlocks()) {
            if (pcs.get(stop) < t.getStartCodeAddress() || pcs.get(stop) >= t.getStartCodeAddress() + t.getCodeUnitCount()) continue;
            if (t.getExceptionHandlers().size() != 1 || handler >= 0) throw new NaviPatcher.Refused("unexpected try block around stopReverseTethering");
            handler = t.getExceptionHandlers().get(0).getHandlerCodeAddress();
        }
        int at = pcs.indexOf(handler);
        if (at < 0) throw new NaviPatcher.Refused("no handler for stopReverseTethering");
        while (at < code.size() && !(code.get(at) instanceof OffsetInstruction)) at++;
        if (at < 1 || at >= code.size() || !calls(code.get(at - 1), LOG, "e")) throw new NaviPatcher.Refused("unexpected stopReverseTethering handler");
        Instruction jump = code.get(at);
        int back = target(jump, pcs.get(at)), ret = pcs.indexOf(back);
        if (ret < 0 || code.get(ret).getOpcode() != Opcode.RETURN_VOID) throw new NaviPatcher.Refused("the handler does not return");
        int offset = after - pcs.get(at);
        if (jump.getOpcode() != Opcode.GOTO_16 || offset < Short.MIN_VALUE || offset > Short.MAX_VALUE)
            throw new NaviPatcher.Refused("unexpected jump in the handler: " + jump.getOpcode());
        code.set(at, new ImmutableInstruction20t(Opcode.GOTO_16, offset));
        return new ImmutableMethod(m.getDefiningClass(), m.getName(), m.getParameters(), m.getReturnType(), m.getAccessFlags(),
                m.getAnnotations(), m.getHiddenApiRestrictions(),
                new ImmutableMethodImplementation(impl.getRegisterCount(), code, impl.getTryBlocks(), impl.getDebugItems()));
    }

    private static int target(Instruction i, int pc) throws NaviPatcher.Refused {
        if (!(i instanceof OffsetInstruction) || i.getOpcode().name.startsWith("if-") || i.getOpcode().name.contains("switch"))
            throw new NaviPatcher.Refused("expected a goto after stopReverseTethering");
        return pc + ((OffsetInstruction) i).getCodeOffset();
    }

    private static boolean calls(Instruction i, String cls, String name) {
        if (!(i instanceof ReferenceInstruction) || !(((ReferenceInstruction) i).getReference() instanceof MethodReference)) return false;
        MethodReference r = (MethodReference) ((ReferenceInstruction) i).getReference();
        return r.getDefiningClass().equals(cls) && r.getName().equals(name);
    }
}
