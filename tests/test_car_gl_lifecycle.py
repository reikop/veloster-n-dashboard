"""Check real car mesh uploads and releases with a host GL handle registry, without an SDK."""
from pathlib import Path
import re
import subprocess
import tempfile
import unittest

from test_quick_entry_runtime import java_tools

ROOT = Path(__file__).resolve().parents[1]
CAR = ROOT / 'apps/dashboard/src/com/veloster/car3d'
EGL = 'javax.microedition.khronos.egl'

GL = '''import java.util.*;
public class GLES20 {
 public static final Set<Integer> buffers=new HashSet<>(), textures=new HashSet<>();
 public static final Set<Integer> programs=new HashSet<>();
 public static int next=1, uploads;
 public static long bytes;
 private static void gen(Set<Integer> live,int count,int[] ids,int offset){
  for(int i=0;i<count;i++){ids[offset+i]=next++;live.add(ids[offset+i]);}
 }
 private static void delete(Set<Integer> live,int count,int[] ids,int offset){
  for(int i=0;i<count;i++){
   int id=ids[offset+i];
   if(id!=0&&!live.remove(id))throw new AssertionError("stale or double deletion "+id);
  }
 }
 public static void glGenBuffers(int n,int[] a,int i){gen(buffers,n,a,i);}
 public static void glDeleteBuffers(int n,int[] a,int i){delete(buffers,n,a,i);}
 public static void glGenTextures(int n,int[] a,int i){gen(textures,n,a,i);}
 public static void glDeleteTextures(int n,int[] a,int i){delete(textures,n,a,i);}
 public static void glBindBuffer(int target,int id){assert id==0||buffers.contains(id):"stale buffer";}
 public static void glBindTexture(int target,int id){assert id==0||textures.contains(id):"stale texture";}
 public static void glBufferData(int t,int n,java.nio.Buffer b,int usage){assert n==b.remaining();uploads++;bytes+=n;}
 public static int glCreateProgram(){programs.add(next);return next++;}
 public static void glUseProgram(int id){assert id==0||programs.contains(id):"stale program";}
 public static void glDeleteProgram(int id){assert programs.remove(id);}
 public static void glGetProgramiv(int id,int what,int[] ok,int i){ok[i]=1;}
 public static void glGetShaderiv(int id,int what,int[] ok,int i){ok[i]=1;}
'''


def stubs():
    # Only handle ownership is modeled. Drawing and matrix operations are no-ops.
    source = (CAR / 'CarRenderer.java').read_text(encoding='utf-8')

    def names(owner, pattern):
        return sorted(set(re.findall(owner + r'\.(' + pattern + r')\b', source)))

    def constants(owner):
        return ''.join(f'public static final int {name}={i};\n'
                       for i, name in enumerate(names(owner, '[A-Z0-9_]+'), 1))

    gl = GL + constants('GLES20')
    for method in names('GLES20', 'gl[A-Za-z0-9]+'):
        if ' ' + method + '(' not in GL:
            gl += f'public static int {method}(Object... args){{return 1;}}\n'
    matrix = ''.join(f'public static boolean {name}(Object... args){{return true;}}\n'
                     for name in names('Matrix', '[a-zA-Z]+'))
    return {
        'android.graphics.Bitmap': 'public class Bitmap {}',
        'android.util.Log': 'public class Log {public static void i(String tag,String message){}}',
        'android.opengl.GLES20': gl + '}',
        'android.opengl.GLUtils': 'public class GLUtils {public static void texImage2D(Object... args){}}',
        'android.opengl.Matrix': 'public class Matrix {' + matrix + '}',
        'android.opengl.GLSurfaceView': f'''import {EGL}.*;
public class GLSurfaceView {{public interface EGLConfigChooser {{EGLConfig chooseConfig(EGL10 e,EGLDisplay d);}}}}''',
        'javax.microedition.khronos.opengles.GL10': 'public interface GL10 {}',
        EGL + '.EGLConfig': 'public class EGLConfig {}',
        EGL + '.EGLDisplay': 'public class EGLDisplay {}',
        EGL + '.EGL10': 'public interface EGL10 {' + constants('EGL10') +
                        'boolean eglChooseConfig(EGLDisplay d,int[] a,EGLConfig[] c,int n,int[] found);}',
    }


HARNESS = '''import static android.opengl.GLES20.*;
import android.graphics.Bitmap;
import java.io.*;
import java.util.*;
public class MeshCheck {
 static int count;
 static long size;
 static void draw(CarRenderer renderer,int generation){
  int serial=next;
  for(int i=0;i<12;i++){
   renderer.setState(new CarState(),i%2==0);
   assert renderer.drawFrame()==CarScene.TRACK;
   assert buffers.size()==count&&uploads==generation*count&&bytes==generation*size:"missing or repeated upload";
   if(i==0)serial=next;
   assert next==serial:"GL objects recreated on steady frames";
   assert textures.size()==6:"lamps, sky, cube, asphalt and plate";
  }
 }
 public static void main(String[] args)throws Exception{
  CarModel m;
  try(InputStream in=new FileInputStream(new File(args[0],"veloster_n.bin"))){m=CarModel.read(in);}
  try(InputStream in=new FileInputStream(new File(args[0],"motion.idx"))){m.readMotion(in);}
  for(CarModel.Chunk c:m.chunks){
   count+=2;size+=c.vertexData.capacity()+c.indexData.capacity();
   if(c.motionData!=null){count++;size+=c.motionData.capacity();}
  }
  assert count>m.chunks.length*2:"exercise optional motion indices";
  CarRenderer r=new CarRenderer();
  r.onSurfaceCreated(null,null);r.onSurfaceChanged(null,520,312);
  r.releaseMesh();
  r.setAsphalt(new Bitmap());r.setPlate(new Bitmap());
  try(InputStream in=new FileInputStream(new File(args[0],"bg_track.cube"))){
   r.setBackdrop(CarScene.TRACK,new Bitmap(),CarScene.readCube(in));
  }
  assert r.drawFrame()==-1:"mesh still loading";
  Set<Integer> environment=new HashSet<>(textures);
  assert environment.size()==4;
  Set<Integer> initialPrograms=new HashSet<>(programs);
  r.setModel(m,new Bitmap(),new Bitmap());
  r.releaseMesh();  // interrupted before upload
  for(int generation=1;generation<=4;generation++){
   draw(r,generation);
   if(generation==4)break;  // context lost without a pause
   r.releaseMesh();r.releaseMesh();
   assert buffers.isEmpty()&&textures.equals(environment):"pause must free only mesh and lamps";
   assert programs.equals(initialPrograms);
  }
  // Names never repeat in this fake driver. Touching an old context's names is an error.
  buffers.clear();textures.clear();programs.clear();
  r.onSurfaceCreated(null,null);r.onSurfaceChanged(null,520,312);
  r.releaseMesh();
  draw(r,5);
  r.releaseMesh();
  assert buffers.isEmpty()&&textures.size()==4;
 }
}'''


class CarGlLifecycleTests(unittest.TestCase):
    def test_mesh_release_resume_and_context_loss(self):
        java, javac = java_tools()
        files = [CAR / (name + '.java') for name in
                 ('CarRenderer', 'CarModel', 'CarScene', 'CarState', 'CarCamera')]
        files.append(ROOT / 'apps/neondrive/src/com/veloster/neondrive/DriveSignals.java')
        with tempfile.TemporaryDirectory() as tmp:
            for name, source in {**stubs(), 'com.veloster.car3d.MeshCheck': HARNESS}.items():
                path = Path(tmp, *name.split('.')).with_suffix('.java')
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text('package ' + name.rsplit('.', 1)[0] + ';\n' + source, encoding='utf-8')
                files.append(path)
            subprocess.run([javac, '-encoding', 'UTF-8', '-d', tmp, *map(str, files)], check=True)
            subprocess.run([java, '-ea', '-cp', tmp, 'com.veloster.car3d.MeshCheck',
                            str(ROOT / 'apps/dashboard/assets/car3d')], check=True, timeout=20)
