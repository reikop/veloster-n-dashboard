"""Verify OEM AV dispatch against a simulated automotive service."""
from pathlib import Path
import subprocess
import tempfile
import unittest

from test_quick_entry_runtime import java_tools

VEHICLE = Path(__file__).resolve().parents[1] / "shared/src/com/veloster/vehicle"
MANAGER = """package com.hkmc.media;
public class MicomAudioManager {
    public static int mode=4,stream=0,calls;
    public static int[] av={0,10,20}, live=av;
    public MicomAudioManager(android.content.Context context){}
    public int getAudioMode(){return mode;}
    public int getCurrentStreamType(){return stream;}
    public boolean isAvStream(int s){return s==0;}
    public int getSoundSetting(int key){
        return key>=21?av[key-21]:live[key-8];
    }
    public boolean setBassMidTreb(int b,int m,int t){
        calls++;av=live=new int[]{b,m,t};return true;
    }
}"""

HARNESS = """import com.veloster.vehicle.MicomTone;
import static com.hkmc.media.MicomAudioManager.*;
import java.util.Arrays;
class Check {
    public static void main(String[] args){
        MicomTone port=new MicomTone(new android.content.Context());
        assert Arrays.equals(port.read(),new int[]{-10,0,10});
        int[] edit={5,-8,3};
        assert port.write(edit);
        assert Arrays.equals(av,new int[]{15,2,13});
        assert Arrays.equals(port.read(),edit);
        assert !port.write(new int[]{-11,1,4});
        mode=12;
        assert port.read()==null && !port.write(edit);
        mode=0;
        assert port.read()==null && !port.write(edit);
        mode=4;stream=3;
        assert port.read()==null && !port.write(edit);
        stream=0;live=new int[]{10,10,10};
        assert port.read()==null;
        av=live=new int[]{10,-1,10};
        assert port.read()==null;
        assert calls==1;
    }
}"""


class VehicleEqTest(unittest.TestCase):
    def test_common_tone(self):
        java, javac = java_tools()
        with tempfile.TemporaryDirectory() as tmp:
            sources = [VEHICLE / "VehicleEq.java", VEHICLE / "MicomTone.java"]
            for name, data in (
                ("Context", "package android.content; public class Context {"
                            "public Context getApplicationContext(){return this;}}"),
                ("MicomAudioManager", MANAGER), ("Check", HARNESS)
            ):
                path = Path(tmp) / (name + ".java")
                path.write_text(data)
                sources.append(path)
            subprocess.run([javac, "-d", tmp, *sources], check=True)
            subprocess.run([java, "-ea", "-cp", tmp, "Check"], check=True)
