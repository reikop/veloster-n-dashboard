package com.veloster.navipatch;

import java.io.*;
import java.nio.*;
import java.util.*;
import org.jf.dexlib2.Opcode;
import org.jf.dexlib2.Opcodes;
import org.jf.dexlib2.dexbacked.DexBackedDexFile;
import org.jf.dexlib2.iface.ClassDef;
import org.jf.dexlib2.iface.Method;
import org.jf.dexlib2.iface.instruction.Instruction;
import org.jf.dexlib2.iface.instruction.OffsetInstruction;
import org.jf.dexlib2.immutable.*;
import org.jf.dexlib2.immutable.instruction.*;
import org.jf.dexlib2.immutable.reference.*;

/** The Bluetooth PAN patch without factory files: two bool resources and the reverse-tethering stop branch (BluetoothPatcher). */
public class BluetoothPatchTest {
 static void check(boolean v,String m){if(!v)throw new AssertionError(m);}

 /** A UTF-8 string pool. */
 static byte[] pool(String... s)throws IOException{
  ByteArrayOutputStream data=new ByteArrayOutputStream();int[] off=new int[s.length];
  for(int i=0;i<s.length;i++){off[i]=data.size();byte[] b=s[i].getBytes("UTF-8");data.write(s[i].length());data.write(b.length);data.write(b);data.write(0);}
  while(data.size()%4!=0)data.write(0);
  int head=28,size=head+4*s.length+data.size();
  ByteBuffer o=ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN);
  o.putShort((short)1).putShort((short)head).putInt(size).putInt(s.length).putInt(0).putInt(0x100).putInt(head+4*s.length).putInt(0);
  for(int x:off)o.putInt(x);o.put(data.toByteArray());return o.array();
 }
 /** A type chunk of `type` with simple entries (key index, data type, value); null = no entry. */
 static byte[] type(int type,int[][] entries){
  int head=20+64,n=entries.length,size=head+4*n+16*n;
  ByteBuffer o=ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN);
  o.putShort((short)0x201).putShort((short)head).putInt(size).put((byte)type).put((byte)0).putShort((short)0).putInt(n).putInt(head+4*n);
  o.putInt(64);o.position(head);
  for(int i=0;i<n;i++)o.putInt(entries[i]==null?-1:16*i);
  for(int[] e:entries){if(e==null){o.position(o.position()+16);continue;}o.putShort((short)8).putShort((short)0).putInt(e[0]).putShort((short)8).put((byte)0).put((byte)e[1]).putInt(e[2]);}
  return o.array();
 }
 static byte[] table(byte[]... types)throws IOException{
  byte[] typeStrings=pool("attr","bool","string"),keyStrings=pool("other","profile_supported_pan","profile_default_start_pan");
  ByteArrayOutputStream body=new ByteArrayOutputStream();body.write(typeStrings);body.write(keyStrings);for(byte[] t:types)body.write(t);
  int head=288,size=head+body.size();
  ByteBuffer p=ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN);
  p.putShort((short)0x200).putShort((short)head).putInt(size).putInt(0x7f);p.position(268);p.putInt(head).putInt(0).putInt(head+typeStrings.length).putInt(0);
  p.position(head);p.put(body.toByteArray());
  byte[] global=pool("x");
  ByteBuffer t=ByteBuffer.allocate(12+global.length+size).order(ByteOrder.LITTLE_ENDIAN);
  t.putShort((short)2).putShort((short)12).putInt(12+global.length+size).putInt(1).put(global).put(p.array());
  return t.array();
 }
 static ImmutableInstruction invoke(Opcode op,String cls,String name,String ret,String... params){
  return new ImmutableInstruction35c(op,0,0,0,0,0,0,new ImmutableMethodReference(cls,name,Arrays.asList(params),ret));
 }
 /** handlePanDeviceStateChange as the factory build has it, shortened: the stop call, its goto, and the handler. */
 static Method stand(boolean logged){
  List<ImmutableInstruction> c=new ArrayList<ImmutableInstruction>();
  c.add(new ImmutableInstruction21t(Opcode.IF_NEZ,1,4));                          // 0: if-nez v1, +4 -> 4
  c.add(new ImmutableInstruction10x(Opcode.RETURN_VOID));                          // 2
  c.add(new ImmutableInstruction10x(Opcode.NOP));                                  // 3
  c.add(invoke(Opcode.INVOKE_INTERFACE,BluetoothPatcher.NMS,"stopReverseTethering","V")); // 4 (3 units)
  c.add(new ImmutableInstruction20t(Opcode.GOTO_16,8));                            // 7 -> 15
  c.add(new ImmutableInstruction11x(Opcode.MOVE_EXCEPTION,0));                     // 9 handler
  c.add(logged?invoke(Opcode.INVOKE_STATIC,BluetoothPatcher.LOG,"e","I","Ljava/lang/String;","Ljava/lang/String;")
             :invoke(Opcode.INVOKE_STATIC,BluetoothPatcher.LOG,"d","I","Ljava/lang/String;","Ljava/lang/String;")); // 10
  c.add(new ImmutableInstruction20t(Opcode.GOTO_16,2-13));                         // 13 -> 2 return-void
  c.add(new ImmutableInstruction10x(Opcode.RETURN_VOID));                          // 15: the success path
  List<ImmutableTryBlock> tries=Collections.singletonList(new ImmutableTryBlock(4,3,
    Collections.singletonList(new ImmutableExceptionHandler("Ljava/lang/Exception;",9))));
  return new ImmutableMethod(BluetoothPatcher.PAN,BluetoothPatcher.STATE,null,"V",0x2,null,null,new ImmutableMethodImplementation(4,c,tries,null));
 }
 static int pc(List<Instruction> code,int index){int pc=0;for(int i=0;i<index;i++)pc+=code.get(i).getCodeUnits();return pc;}

 public static void main(String[] a)throws Exception{
  // resources: both PAN bools in every configuration, nothing else
  byte[] arsc=table(type(2,new int[][]{{0,0x12,0},{1,0x12,0},null,{2,0x12,0}}),type(3,new int[][]{{1,0x03,5}}),type(2,new int[][]{null,{1,0x12,0}}));
  byte[] out=BluetoothPatcher.resources(arsc);
  List<Integer> changed=new ArrayList<Integer>();for(int i=0;i<arsc.length;i++)if(arsc[i]!=out[i])changed.add(i);
  check(changed.size()==12,"three bool values change, four bytes each: "+changed);
  for(int i:changed)check(out[i]==(byte)0xff,"true is all ones");
  check(Arrays.equals(BluetoothPatcher.resources(out),out),"already on stays on");
  try{ArscBools.enable(arsc,new String[]{"profile_supported_hid"},null);check(false,"a missing bool must be refused");}catch(IOException expected){}
  try{BluetoothPatcher.resources(table(type(2,new int[][]{{1,0x10,0},{2,0x12,0}})));check(false,"a non-boolean value must be refused");}catch(IOException expected){}
  try{BluetoothPatcher.resources(new byte[40]);check(false,"not a table");}catch(IOException expected){}

  // the stop branch: the handler's goto goes where the successful stop goes
  Method fixed=BluetoothPatcher.repair(stand(true));
  List<Instruction> code=new ArrayList<Instruction>();for(Instruction i:fixed.getImplementation().getInstructions())code.add(i);
  check(code.size()==9,"no instruction added or removed");
  int units=0;for(Instruction i:code)units+=i.getCodeUnits();
  int before=0;for(Instruction i:stand(true).getImplementation().getInstructions())before+=i.getCodeUnits();
  check(units==before,"same code size");
  int jump=pc(code,7);check(jump+((OffsetInstruction)code.get(7)).getCodeOffset()==15,"handler continues at the success path: "+((OffsetInstruction)code.get(7)).getCodeOffset());
  check(code.get(4) instanceof OffsetInstruction&&((OffsetInstruction)code.get(4)).getCodeOffset()==8,"the success goto is untouched");
  try{BluetoothPatcher.repair(stand(false));check(false,"a handler without Log.e must be refused");}catch(NaviPatcher.Refused expected){}

  // the whole rewrite on a stand-in PanService (already a plain dex: nothing to deodex)
  ClassDef pan=new ImmutableClassDef(BluetoothPatcher.PAN,0x30001,"Ljava/lang/Object;",null,null,null,null,null,Collections.singletonList(stand(true)),null);
  ClassDef other=new ImmutableClassDef("Lcom/android/bluetooth/Other;",0x1,"Ljava/lang/Object;",null,null,null,null,null,null,null);
  NaviPatcher.Log quiet=new NaviPatcher.Log(){public void line(String s){}public void progress(int p){}};
  NaviPatcher.Result r=BluetoothPatcher.rewrite(Arrays.asList(other,pan),null,null,quiet);
  check(r.classes==2&&r.wrapped.size()==1,"one method repaired in two classes");
  for(ClassDef c:new DexBackedDexFile(Opcodes.forApi(17),r.dex).getClasses())check((c.getAccessFlags()&~0xffff)==0,"no dexopt marks: "+c.getType());
  try{BluetoothPatcher.rewrite(Collections.singletonList(other),null,null,quiet);check(false,"no PanService must be refused");}catch(NaviPatcher.Refused expected){}
  System.out.println("PASS: Bluetooth PAN patch resources, the stop branch repair and refusals");
 }
}
