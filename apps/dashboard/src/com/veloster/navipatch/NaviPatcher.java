package com.veloster.navipatch;

import com.google.common.collect.ImmutableList;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.jf.dexlib2.DexFileFactory;
import org.jf.dexlib2.Format;
import org.jf.dexlib2.Opcode;
import org.jf.dexlib2.Opcodes;
import org.jf.dexlib2.VersionMap;
import org.jf.dexlib2.analysis.AnalysisException;
import org.jf.dexlib2.analysis.AnalyzedInstruction;
import org.jf.dexlib2.analysis.ClassPath;
import org.jf.dexlib2.analysis.ClassPathResolver;
import org.jf.dexlib2.analysis.InlineMethodResolver;
import org.jf.dexlib2.analysis.MethodAnalyzer;
import org.jf.dexlib2.dexbacked.DexBackedDexFile;
import org.jf.dexlib2.dexbacked.DexBackedOdexFile;
import org.jf.dexlib2.iface.ClassDef;
import org.jf.dexlib2.iface.DexFile;
import org.jf.dexlib2.iface.Method;
import org.jf.dexlib2.iface.MethodImplementation;
import org.jf.dexlib2.iface.MultiDexContainer;
import org.jf.dexlib2.iface.instruction.Instruction;
import org.jf.dexlib2.immutable.ImmutableClassDef;
import org.jf.dexlib2.immutable.ImmutableMethod;
import org.jf.dexlib2.immutable.ImmutableMethodImplementation;
import org.jf.dexlib2.immutable.ImmutableMethodParameter;
import org.jf.dexlib2.immutable.instruction.ImmutableInstruction;
import org.jf.dexlib2.immutable.instruction.ImmutableInstruction10x;
import org.jf.dexlib2.immutable.instruction.ImmutableInstruction35c;
import org.jf.dexlib2.immutable.reference.ImmutableMethodReference;
import org.jf.dexlib2.writer.io.MemoryDataStore;
import org.jf.dexlib2.writer.pool.DexPool;

/**
 * Makes the navigation OSD patch from the head unit's own factory navigation (HKMC_Navi_ExSL, com.mnsoft.navi), so no
 * factory code is ever distributed: the odex is deodexed against the head unit's own framework (dexlib2, the way
 * baksmali deodex does it), the OSD and cluster entry points are renamed vnOrig* and get wrappers into VnOsdBridge
 * (the dashboard's own code, merged from bridge.dex), and one standard classes.dex comes out.
 *
 * The optional map patch replaces two calls with calls of identical width. No code offset, branch, try block or debug item
 * moves. Deodexing swaps optimised instructions for their standard forms of the same size; that is checked per method.
 * Plain Java with dexlib2 (no Android): the same code runs on the head unit and in host tests.
 */
public final class NaviPatcher {
    /** Bumped when the bridge or the wrapped methods change: an older patched navigation is offered an update. */
    public static final int VERSION = 4;

    /** Our backups (navi-data-yyyyMMdd-HHmmss.tar / .tgz, nothing else) beyond the newest `keep`, by the time in the name. */
    static java.util.List<String> oldBackups(String[] names, int keep) {
        java.util.List<String> ours = new java.util.ArrayList<String>();
        if (names != null) for (String n : names) if (n.matches("navi-data-\\d{8}-\\d{6}\\.(tar|tgz)")) ours.add(n);
        java.util.Collections.sort(ours);
        return ours.subList(0, Math.max(0, ours.size() - keep));
    }
    public static final String BRIDGE = "Lcom/mnsoft/navi/popup/VnOsdBridge;";
    static final int API = 17;

    /** One wrapped factory method: class, name, parameter types, and the bridge method (null: hide, then original). */
    static final class Wrap {
        final String cls, name, bridge;
        final String[] params;
        Wrap(String cls, String name, String bridge, String... params) { this.cls = cls; this.name = name; this.bridge = bridge; this.params = params; }
        String orig() { return "vnOrig" + Character.toUpperCase(name.charAt(0)) + name.substring(1); }
    }

    static final String POPUP = "Lcom/mnsoft/navi/popup/NaviPopupManager;", NATIVE = "Lcom/mnsoft/navi/NativeCall;",
        PARSER = "Lcom/mnsoft/navi/message/NaviClusterParser;", CLUSTER = "Lcom/mnsoft/navi/cluster/NaviClusterManager;";
    static final List<Wrap> WRAPS = Collections.unmodifiableList(java.util.Arrays.asList(
        new Wrap(POPUP, "requestShowOSDPopup", "popup", "I", "I", "I", "Ljava/lang/String;", "[B"),
        new Wrap(POPUP, "requestHideOSDPopup", null),
        new Wrap(NATIVE, "showOSDView", "nativeImage", "[B"),
        new Wrap(NATIVE, "showOsd", "nativeText", "Ljava/lang/String;", "I"),
        new Wrap(NATIVE, "HideOSDView", null),
        new Wrap(NATIVE, "HideOSDTextOnGoing", null),
        // cluster guidance: the bridge gets a copy first, then the factory method runs unchanged
        new Wrap(PARSER, "mainParserToIL", "cluster", "[B", "I"),
        new Wrap(CLUSTER, "sendClusterData", "clusterData", "I", "[I", "[D", "[Ljava/lang/String;", "[B"),
        // v2, the ADAS monitor: the ADAS horizon in all three engine forms (libExSLNavi sendAdasData: ADASIS v2 bytes
        // 0x6A..0x9E, the 0x17D4.. arrays, the 0x31.. united arrays; the factory Java code handles only part of the first).
        // sendClusterParser is not wrapped: the engine's JNI layer never calls it in this build.
        new Wrap(NATIVE, "sendClusterADASParser", "rawAdas", "[B", "I"),
        new Wrap(NATIVE, "sendClusterADASUnited", "adasUnited", "I", "[I", "[D", "[Ljava/lang/String;", "[B"),
        new Wrap(NATIVE, "sendClusterADAS20", "adas20", "I", "[I", "[D", "[Ljava/lang/String;")));

    /** Wrappers that give the bridge a copy and then run the factory method unchanged (the others replace it). */
    static boolean copyFirst(Wrap w) {
        return w.bridge != null && (w.cls.equals(PARSER) || w.cls.equals(CLUSTER) || w.name.startsWith("sendCluster"));
    }

    public interface Log {
        void line(String s);
        /** 0..100 through the patch: the framework read, then class by class. */
        void progress(int percent);
    }

    public static final class Result {
        public final byte[] dex;
        public final int classes, deodexedMethods;
        public final List<String> wrapped;
        Result(byte[] dex, int classes, int deodexedMethods, List<String> wrapped) {
            this.dex = dex; this.classes = classes; this.deodexedMethods = deodexedMethods; this.wrapped = wrapped;
        }
    }

    /** Refused: the input is not the navigation this patch knows, or a step could not be done safely. */
    public static final class Refused extends IOException {
        public Refused(String why) { super(why); }
    }

    private NaviPatcher() {}

    /**
     * odex: /system/app/HKMC_Navi_ExSL.odex; frameworkDirs: where its boot class path (/system/framework/*.odex)
     * is; bridgeDex: the dashboard's bridge classes.
     */
    public static Result patch(File odex, List<String> frameworkDirs, byte[] bridgeDex, Log log) throws IOException {
        Opcodes opcodes = Opcodes.forApi(API);
        MultiDexContainer<? extends DexBackedDexFile> container = DexFileFactory.loadDexContainer(odex, opcodes);
        List<String> names = container.getDexEntryNames();
        if (names.size() != 1) throw new Refused("expected one dex in " + odex + ", found " + names.size());
        MultiDexContainer.DexEntry<? extends DexBackedDexFile> entry = container.getEntry(names.get(0));
        DexBackedDexFile dex = entry.getDexFile();
        if (!(dex instanceof DexBackedOdexFile)) throw new Refused("not an odex: " + odex);
        DexBackedOdexFile odexFile = (DexBackedOdexFile) dex;
        log.line("odex " + odexFile.getOdexVersion() + ", boot class path " + odexFile.getDependencies().size() + " entries");
        log.progress(3);
        // as baksmali deodex: boot class path from the odex's own dependency list, package-private access unchecked
        ClassPathResolver resolver = new ClassPathResolver(frameworkDirs, Collections.<String>emptyList(), entry);
        ClassPath classPath = new ClassPath(resolver.getResolvedClassProviders(), false, VersionMap.mapApiToArtVersion(API));
        InlineMethodResolver inline = InlineMethodResolver.createInlineMethodResolver(odexFile.getOdexVersion());
        log.progress(15);
        return rewrite(odexFile.getClasses(), classPath, inline, bridgeDex, log);
    }

    /** Deodexes (when a method has optimised instructions), wraps, adds the bridge and writes one dex. */
    static Result rewrite(Iterable<? extends ClassDef> input, ClassPath classPath, InlineMethodResolver inline, byte[] bridgeDex, Log log)
            throws IOException {
        Opcodes opcodes = Opcodes.forApi(API);
        DexPool pool = new DexPool(opcodes);
        int classes = 0, deodexed = 0;
        List<String> wrapped = new ArrayList<String>();
        boolean bridgeClash = false;
        DexFile bridge = new DexBackedDexFile(opcodes, bridgeDex);
        boolean canPace = NaviMapPatch.available(input, bridge.getClasses());
        boolean paced = false;
        int total = 0;
        for (ClassDef ignored : input) total++;
        for (ClassDef c : input) {
            if (total > 0 && classes % 8 == 0) log.progress(15 + 80 * classes / total);
            if (c.getType().equals(BRIDGE)) bridgeClash = true;
            List<Method> direct = new ArrayList<Method>(), virtual = new ArrayList<Method>();
            int[] count = {0};
            for (Method m : c.getDirectMethods()) direct.add(deodex(classPath, inline, m, count));
            for (Method m : c.getVirtualMethods()) virtual.add(deodex(classPath, inline, m, count));
            deodexed += count[0];
            if (canPace && NaviMapPatch.GL.equals(c.getType())) paced = NaviMapPatch.apply(direct);
            for (Wrap w : WRAPS) {
                if (!w.cls.equals(c.getType())) continue;
                int at = find(direct, w);
                if (at < 0) throw new Refused("method not found: " + w.cls + "->" + w.name);
                Method orig = direct.get(at);
                if ((orig.getAccessFlags() & 0x8) == 0 || !"V".equals(orig.getReturnType())) throw new Refused("unexpected signature: " + w.name);
                direct.set(at, renamed(orig, w.orig()));
                direct.add(wrapper(w));
                wrapped.add(w.cls + "->" + w.name);
            }
            // dexopt leaves its own marks in an odex's class flags (0x10000 pre-verified, 0x20000 optimised): a standard
            // dex must not carry them (the verifier rejects "invalid class flags"), as baksmali drops them too
            pool.internClass(new ImmutableClassDef(c.getType(), c.getAccessFlags() & 0xffff, c.getSuperclass(), c.getInterfaces(),
                    c.getSourceFile(), c.getAnnotations(), c.getStaticFields(), c.getInstanceFields(), direct, virtual));
            classes++;
        }
        if (bridgeClash) throw new Refused("the navigation already contains VnOsdBridge (already patched?)");
        if (wrapped.size() != WRAPS.size()) throw new Refused("wrapped " + wrapped.size() + " of " + WRAPS.size() + " methods");
        log.line(paced ? "Map pacing enabled" : "Factory map timing retained");
        int bridgeClasses = 0;
        for (ClassDef c : bridge.getClasses()) {
            if (NaviMapPatch.PACE.equals(c.getType())) {
                if (paced) pool.internClass(c);
                continue;
            }
            if (!c.getType().startsWith("Lcom/mnsoft/navi/popup/VnOsdBridge")) throw new Refused("unexpected bridge class " + c.getType());
            pool.internClass(c);
            bridgeClasses++;
        }
        if (bridgeClasses == 0) throw new Refused("empty bridge");
        MemoryDataStore out = new MemoryDataStore();
        log.progress(96);
        pool.writeTo(out);
        byte[] data = java.util.Arrays.copyOf(out.getData(), out.getSize());
        log.progress(100);
        log.line(classes + " classes, " + deodexed + " methods deodexed, " + wrapped.size() + " wrapped, " + bridgeClasses + " bridge classes, " + data.length + " bytes");
        return new Result(data, classes, deodexed, Collections.unmodifiableList(wrapped));
    }

    static boolean hasMapPace(byte[] dex) {
        for (ClassDef c : new DexBackedDexFile(Opcodes.forApi(API), dex).getClasses())
            if (NaviMapPatch.GL.equals(c.getType()))
                for (Method m : c.getDirectMethods())
                    if (NaviMapPatch.ref(NaviMapPatch.GL,"vnDrawInterval","I","I").equals(m)) return true;
        return false;
    }

    /** The method with its optimised instructions replaced (MethodAnalyzer), or itself when it has none. */
    static Method deodex(ClassPath classPath, InlineMethodResolver inline, Method m, int[] count) throws Refused {
        MethodImplementation impl = m.getImplementation();
        if (impl == null) return m;
        boolean odexed = false;
        int units = 0;
        for (Instruction i : impl.getInstructions()) {
            units += i.getCodeUnits();
            if (i.getOpcode().odexOnly()) odexed = true;
        }
        if (!odexed) return m;
        MethodAnalyzer analyzer = new MethodAnalyzer(classPath, m, inline, false);
        AnalysisException failure = analyzer.getAnalysisException();
        if (failure != null) throw new Refused("analysis failed in " + name(m) + ": " + failure.getMessage());
        List<Instruction> out = new ArrayList<Instruction>();
        int newUnits = 0;
        for (AnalyzedInstruction a : analyzer.getAnalyzedInstructions()) {
            Instruction i = a.getInstruction();
            if (i.getOpcode().format == Format.UnresolvedOdexInstruction || i.getOpcode().odexOnly())
                throw new Refused("unresolved optimised instruction in " + name(m));
            out.add(i);
            newUnits += i.getCodeUnits();
        }
        if (newUnits != units) throw new Refused("code size changed in " + name(m));
        count[0]++;
        return new ImmutableMethod(m.getDefiningClass(), m.getName(), m.getParameters(), m.getReturnType(), m.getAccessFlags(),
                m.getAnnotations(), m.getHiddenApiRestrictions(),
                new ImmutableMethodImplementation(impl.getRegisterCount(), out, impl.getTryBlocks(), impl.getDebugItems()));
    }

    static int find(List<Method> methods, Wrap w) {
        for (int i = 0; i < methods.size(); i++) {
            Method m = methods.get(i);
            if (!m.getName().equals(w.name) || m.getParameterTypes().size() != w.params.length) continue;
            boolean same = true;
            for (int k = 0; k < w.params.length; k++) same &= m.getParameterTypes().get(k).toString().equals(w.params[k]);
            if (same) return i;
        }
        return -1;
    }

    static Method renamed(Method m, String name) {
        return new ImmutableMethod(m.getDefiningClass(), name, m.getParameters(), m.getReturnType(), m.getAccessFlags(),
                m.getAnnotations(), m.getHiddenApiRestrictions(), m.getImplementation());
    }

    /** public static void name(params) { VnOsdBridge.bridge(params); }  or, for a hide: { VnOsdBridge.hide(); vnOrig(); } */
    static Method wrapper(Wrap w) {
        int regs = 0;
        for (String p : w.params) regs += p.equals("J") || p.equals("D") ? 2 : 1;
        if (regs > 5) throw new IllegalStateException("wrapper needs invoke/range: " + w.name);
        List<ImmutableMethodParameter> params = new ArrayList<ImmutableMethodParameter>();
        for (String p : w.params) params.add(new ImmutableMethodParameter(p, (java.util.Set<org.jf.dexlib2.iface.Annotation>) null, null));
        List<String> types = java.util.Arrays.asList(w.params);
        ImmutableList.Builder<ImmutableInstruction> code = ImmutableList.builder();
        if (w.bridge != null) {
            code.add(invoke(regs, new ImmutableMethodReference(BRIDGE, w.bridge, types, "V")));
        } else {
            code.add(invoke(0, new ImmutableMethodReference(BRIDGE, "hide", Collections.<String>emptyList(), "V")));
            code.add(invoke(regs, new ImmutableMethodReference(w.cls, w.orig(), types, "V")));
        }
        if (copyFirst(w))
            code.add(invoke(regs, new ImmutableMethodReference(w.cls, w.orig(), types, "V")));   // copy, then the factory code
        code.add(new ImmutableInstruction10x(Opcode.RETURN_VOID));
        return new ImmutableMethod(w.cls, w.name, params, "V", 0x9 /* public static */,
                (java.util.Set<org.jf.dexlib2.iface.Annotation>) null, (java.util.Set<org.jf.dexlib2.HiddenApiRestriction>) null,
                new ImmutableMethodImplementation(regs, code.build(), null, null));
    }

    private static ImmutableInstruction invoke(int regs, ImmutableMethodReference ref) {
        return new ImmutableInstruction35c(Opcode.INVOKE_STATIC, regs, 0, 1, 2, 3, 4, ref);
    }

    private static String name(Method m) { return m.getDefiningClass() + "->" + m.getName(); }
}
