package com.veloster.navipatch;

import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.security.cert.X509Certificate;
import java.util.*;
import java.util.zip.*;
import org.jf.dexlib2.Opcode;
import org.jf.dexlib2.Opcodes;
import org.jf.dexlib2.dexbacked.DexBackedDexFile;
import org.jf.dexlib2.iface.ClassDef;
import org.jf.dexlib2.iface.Method;
import org.jf.dexlib2.iface.instruction.Instruction;
import org.jf.dexlib2.iface.instruction.ReferenceInstruction;
import org.jf.dexlib2.iface.reference.MethodReference;
import org.jf.dexlib2.immutable.*;
import org.jf.dexlib2.immutable.instruction.*;
import org.jf.dexlib2.writer.io.MemoryDataStore;
import org.jf.dexlib2.writer.pool.DexPool;

/** The navigation patch without factory files: wrappers on stand-in classes, and the V1 signature (NaviPatcher, ApkV1Signer). */
public class NaviPatchTest {
 static void check(boolean v,String m){if(!v)throw new AssertionError(m);}
 /** The cluster entry points: the bridge gets a copy, then the factory method runs (v2 adds the raw ADAS / TP paths). */
 static final Set<String> COPY_FIRST=new java.util.HashSet<String>(Arrays.asList("mainParserToIL","sendClusterData","sendClusterADASParser","sendClusterADASUnited","sendClusterADAS20"));
 static Method stand(String cls,String name,String... params){
  List<ImmutableMethodParameter> ps=new ArrayList<ImmutableMethodParameter>();for(String p:params)ps.add(new ImmutableMethodParameter(p,(Set<org.jf.dexlib2.iface.Annotation>)null,null));
  List<ImmutableInstruction> code=Arrays.<ImmutableInstruction>asList(new ImmutableInstruction11n(Opcode.CONST_4,0,7),new ImmutableInstruction10x(Opcode.RETURN_VOID));
  return new ImmutableMethod(cls,name,ps,"V",0x9,(Set<org.jf.dexlib2.iface.Annotation>)null,(Set<org.jf.dexlib2.HiddenApiRestriction>)null,new ImmutableMethodImplementation(params.length+1,code,null,null));
 }
 static byte[] dex(List<ClassDef> classes)throws IOException{DexPool pool=new DexPool(Opcodes.forApi(17));for(ClassDef c:classes)pool.internClass(c);MemoryDataStore m=new MemoryDataStore();pool.writeTo(m);return Arrays.copyOf(m.getData(),m.getSize());}
 public static void main(String[] a)throws Exception{
  // stand-ins for the four factory classes, each method body "const/4 v0, 7; return-void"
  Map<String,List<Method>> byClass=new LinkedHashMap<String,List<Method>>();
  for(NaviPatcher.Wrap w:NaviPatcher.WRAPS){if(!byClass.containsKey(w.cls))byClass.put(w.cls,new ArrayList<Method>());byClass.get(w.cls).add(stand(w.cls,w.name,w.params));}
  byClass.get(NaviPatcher.POPUP).add(stand(NaviPatcher.POPUP,"requestScreenCapture"));
  List<ClassDef> classes=new ArrayList<ClassDef>();
  // 0x30001: public plus dexopt's pre-verified / optimised marks, as an odex carries them
  for(Map.Entry<String,List<Method>> e:byClass.entrySet())classes.add(new ImmutableClassDef(e.getKey(),0x30001,"Ljava/lang/Object;",null,null,null,null,null,e.getValue(),null));
  byte[] bridge=dex(Collections.<ClassDef>singletonList(new ImmutableClassDef(NaviPatcher.BRIDGE,0x11,"Ljava/lang/Object;",null,null,null,null,null,
    Collections.singletonList(stand(NaviPatcher.BRIDGE,"hide")),null)));
  final List<String> log=new ArrayList<String>();final List<Integer> pct=new ArrayList<Integer>();
  NaviPatcher.Result r=NaviPatcher.rewrite(classes,null,null,bridge,new NaviPatcher.Log(){public void line(String s){log.add(s);}public void progress(int p){pct.add(p);}});
  check(!pct.isEmpty()&&pct.get(pct.size()-1)==100,"progress ends at 100: "+pct);
  for(int i=1;i<pct.size();i++)check(pct.get(i)>=pct.get(i-1),"progress never goes back: "+pct);
  check(r.wrapped.size()==NaviPatcher.WRAPS.size()&&r.deodexedMethods==0,"all entry points wrapped, nothing to deodex: "+r.wrapped);
  DexBackedDexFile out=new DexBackedDexFile(Opcodes.forApi(17),r.dex);
  Map<String,Method> ms=new HashMap<String,Method>();boolean bridgeIn=false;
  for(ClassDef c:out.getClasses()){if(c.getType().equals(NaviPatcher.BRIDGE))bridgeIn=true;for(Method m:c.getMethods())ms.put(c.getType()+"->"+m.getName(),m);}
  check(bridgeIn,"bridge classes merged");
  for(ClassDef c:out.getClasses())check((c.getAccessFlags()&~0xffff)==0,"no dexopt marks left in class flags: "+c.getType()+" "+Integer.toHexString(c.getAccessFlags()));
  for(NaviPatcher.Wrap w:NaviPatcher.WRAPS){
   Method orig=ms.get(w.cls+"->"+w.orig()),wrap=ms.get(w.cls+"->"+w.name);
   check(orig!=null&&wrap!=null,"renamed original and wrapper: "+w.name);
   List<Instruction> o=new ArrayList<Instruction>();for(Instruction i:orig.getImplementation().getInstructions())o.add(i);
   check(o.size()==2&&o.get(0).getOpcode()==Opcode.CONST_4,"the factory body is unchanged under its new name: "+w.name);
   List<String> calls=new ArrayList<String>();
   for(Instruction i:wrap.getImplementation().getInstructions())if(i.getOpcode()==Opcode.INVOKE_STATIC){MethodReference m=(MethodReference)((ReferenceInstruction)i).getReference();calls.add(m.getDefiningClass()+"->"+m.getName());}
   List<String> want=w.bridge==null?Arrays.asList(NaviPatcher.BRIDGE+"->hide",w.cls+"->"+w.orig())
     :COPY_FIRST.contains(w.name)?Arrays.asList(NaviPatcher.BRIDGE+"->"+w.bridge,w.cls+"->"+w.orig())
     :Collections.singletonList(NaviPatcher.BRIDGE+"->"+w.bridge);
   check(calls.equals(want),"wrapper calls of "+w.name+": "+calls);
   check(wrap.getImplementation().getRegisterCount()==w.params.length&&(wrap.getAccessFlags()&0x9)==0x9,"wrapper is public static with its parameters only: "+w.name);
  }
  check(ms.containsKey(NaviPatcher.POPUP+"->requestScreenCapture")&&!ms.containsKey(NaviPatcher.POPUP+"->vnOrigRequestScreenCapture"),"other methods untouched");
  try{NaviPatcher.rewrite(classes.subList(1,classes.size()),null,null,bridge,new NaviPatcher.Log(){public void line(String s){}public void progress(int p){}});check(false,"a missing class must be refused");}
  catch(NaviPatcher.Refused expected){}
  try{List<ClassDef> twice=new ArrayList<ClassDef>(classes);twice.add(new DexBackedDexFile(Opcodes.forApi(17),bridge).getClasses().iterator().next());
   NaviPatcher.rewrite(twice,null,null,bridge,new NaviPatcher.Log(){public void line(String s){}public void progress(int p){}});check(false,"an already patched navigation must be refused");}
  catch(NaviPatcher.Refused expected){}

  // V1 signature: MANIFEST / SF digests and the PKCS#7 signature, with a throwaway key
  Path tmp=Files.createTempDirectory("vn-sign");
  try{
   Process kt=new ProcessBuilder(Paths.get(System.getProperty("java.home"),"bin","keytool").toString(),"-genkeypair","-keyalg","RSA","-keysize","2048","-alias","k",
     "-dname","CN=test","-validity","2","-storetype","PKCS12","-keystore",tmp.resolve("k.p12").toString(),"-storepass","password","-keypass","password").redirectErrorStream(true).start();
   check(kt.waitFor()==0,"keytool");
   KeyStore ks=KeyStore.getInstance("PKCS12");try(InputStream in=Files.newInputStream(tmp.resolve("k.p12"))){ks.load(in,"password".toCharArray());}
   PrivateKey key=(PrivateKey)ks.getKey("k","password".toCharArray());X509Certificate cert=(X509Certificate)ks.getCertificate("k");
   LinkedHashMap<String,ApkV1Signer.Entry> e=new LinkedHashMap<String,ApkV1Signer.Entry>();
   e.put("AndroidManifest.xml",new ApkV1Signer.Entry(new byte[]{1,2,3},ZipEntry.DEFLATED));
   e.put("resources.arsc",new ApkV1Signer.Entry(new byte[500],ZipEntry.STORED));
   e.put("classes.dex",new ApkV1Signer.Entry(r.dex,ZipEntry.DEFLATED));
   e.put("META-INF/OLD.SF",new ApkV1Signer.Entry(new byte[]{9},ZipEntry.DEFLATED));
   ByteArrayOutputStream apk=new ByteArrayOutputStream();ApkV1Signer.sign(e,key,cert,apk);
   Map<String,byte[]> z=new LinkedHashMap<String,byte[]>();
   try(ZipInputStream in=new ZipInputStream(new ByteArrayInputStream(apk.toByteArray()))){for(ZipEntry x;(x=in.getNextEntry())!=null;){ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[8192];for(int n;(n=in.read(buf))>0;)b.write(buf,0,n);z.put(x.getName(),b.toByteArray());}}
   check(new ArrayList<String>(z.keySet()).equals(Arrays.asList("META-INF/MANIFEST.MF","META-INF/CERT.SF","META-INF/CERT.RSA","AndroidManifest.xml","resources.arsc","classes.dex")),"entries and order, old signature dropped: "+z.keySet());
   String mf=new String(z.get("META-INF/MANIFEST.MF"),"UTF-8"),sf=new String(z.get("META-INF/CERT.SF"),"UTF-8");
   check(mf.contains("Name: classes.dex\r\nSHA1-Digest: "+ApkV1Signer.b64sha1(r.dex)+"\r\n"),"manifest digest of an entry");
   check(sf.contains("SHA1-Digest-Manifest: "+ApkV1Signer.b64sha1(z.get("META-INF/MANIFEST.MF"))),"signature file digest of the manifest");
   Signature s=Signature.getInstance("SHA1withRSA");s.initSign(key);s.update(z.get("META-INF/CERT.SF"));byte[] sig=s.sign();
   byte[] rsa=z.get("META-INF/CERT.RSA");check(Arrays.equals(Arrays.copyOfRange(rsa,rsa.length-sig.length,rsa.length),sig),"PKCS#7 ends with the RSA signature of CERT.SF");
   Signature v=Signature.getInstance("SHA1withRSA");v.initVerify(cert.getPublicKey());v.update(z.get("META-INF/CERT.SF"));check(v.verify(sig),"signature verifies with the certificate");
   check(new String(ApkV1Signer.wrap("Name: "+new String(new char[100]).replace('\0','a')),"UTF-8").contains("\r\n "),"long manifest lines wrap at 72 bytes");
  }finally{try(java.util.stream.Stream<Path> w=Files.walk(tmp)){w.sorted(Comparator.reverseOrder()).forEach(p->p.toFile().delete());}}
  System.out.println("PASS: navigation patch wrappers on stand-in classes ("+NaviPatcher.WRAPS.size()+"), refusals, V1 signature");
 }
}
