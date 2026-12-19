package com.veloster.dashboard;
import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import static com.veloster.dashboard.ReleaseFile.*;

/** No internet. The signed notes asset: what verifies, what is refused, and the two byte ranges a fake curl serves. */
public final class NotesCheck {
    static final Stop GO=new Stop(){public boolean stopped(){return false;}};
    static byte[] make(String release,byte[] text,PrivateKey key,int length)throws Exception{
        Signature s=Signature.getInstance("SHA256withRSA");s.initSign(key);
        s.update(("VNN1\n"+release+"\n").getBytes("US-ASCII"));s.update(text);
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        out.write("VNN1".getBytes("US-ASCII"));
        for(int i=0;i<4;i++)out.write(length>>(8*i));
        out.write(s.sign());out.write(text);
        return out.toByteArray();
    }
    static void rejects(String release,byte[] file,PublicKey key)throws Exception{
        try{ReleaseNotes.verify(release,file,key);}catch(IOException expected){return;}
        throw new AssertionError("unexpected acceptance");
    }
    public static void main(String[] args)throws Exception{
        KeyPairGenerator g=KeyPairGenerator.getInstance("RSA");g.initialize(2048);
        KeyPair k=g.generateKeyPair(),other=g.generateKeyPair();
        byte[] text="## 계기\n\n**변경** 내용\n".getBytes("UTF-8");
        byte[] file=make("1.19.8",text,k.getPrivate(),text.length);
        assert ReleaseNotes.HEAD+text.length==file.length;
        assert ReleaseNotes.verify("1.19.8",file,k.getPublic()).equals("## 계기\n\n**변경** 내용");
        rejects("1.19.7",file,k.getPublic());                     // another release's notes
        rejects("1.19.8",file,other.getPublic());                 // another key
        for(int pos:new int[]{0,4,8,200,263,264,file.length-1}){
            byte[] bad=file.clone();bad[pos]^=1;rejects("1.19.8",bad,k.getPublic());
        }
        rejects("1.19.8",Arrays.copyOf(file,file.length-1),k.getPublic());
        rejects("1.19.8",Arrays.copyOf(file,file.length+1),k.getPublic());
        rejects("1.19.8",make("1.19.8",new byte[0],k.getPrivate(),0),k.getPublic());
        rejects("1.19.8",make("1.19.8",new byte[]{(byte)0xc3,0x28},k.getPrivate(),2),k.getPublic());   // not UTF-8
        byte[] big=new byte[ReleaseNotes.MAX+1];Arrays.fill(big,(byte)'a');
        rejects("1.19.8",make("1.19.8",big,k.getPrivate(),big.length),k.getPublic());
        try{ReleaseNotes.length(Arrays.copyOf(make("1.19.8",text,k.getPrivate(),-1),ReleaseNotes.HEAD));throw new AssertionError();}
        catch(Failure expected){}
        assert ReleaseHttp.version(ReleaseHttp.BASE+"download/v1.19.8"+ReleaseHttp.NOTES,ReleaseHttp.NOTES).equals("1.19.8");
        if(File.separatorChar=='/')served(file,Files.createTempDirectory("notes-test").toFile());
        System.out.println("OK: signed release notes - key, release, bytes, length, UTF-8 and the two ranged requests");
    }
    /** ReleaseHttp.notes against a fake curl: GitHub redirects to the CDN, which serves exactly the asked range. */
    static void served(byte[] file,File dir)throws Exception{
        File data=new File(dir,"notes.bin"),log=new File(dir,"log"),curl=new File(dir,"curl");
        Files.write(data.toPath(),file);
        String cdn="https://release-assets.githubusercontent.com/github-production-release-asset/1430667807/41c533fe-9cce-4819-b5a6-f63d69ea15a5";
        Files.write(curl.toPath(),("#!/usr/bin/env python3\nimport sys\na=sys.argv\nr=a[a.index('--range')+1];u=a[a.index('--url')+1]\n"
            +"open('"+log+"','a').write(r+' '+u.split('/')[2]+'\\n')\no=sys.stdout.buffer\n"
            +"if u.startswith('https://github.com/'):\n"
            +"  assert u=='"+ReleaseHttp.BASE+"download/v1.19.8"+ReleaseHttp.NOTES+"'\n"
            +"  o.write(b'HTTP/1.1 302 Found\\r\\nLocation: "+cdn+"?t=1\\r\\n\\r\\n');sys.exit(0)\n"
            +"s,e=map(int,r.split('-'));d=open('"+data+"','rb').read()\n"
            +"o.write(b'HTTP/1.1 206 Partial Content\\r\\nContent-Range: bytes %d-%d/%d\\r\\nContent-Length: %d\\r\\n\\r\\n'%(s,e,len(d),e-s+1)+d[s:e+1])\n")
            .getBytes("UTF-8"));
        assert curl.setExecutable(true);
        File ca=new File(dir,"ca.pem");Files.write(ca.toPath(),new byte[0]);
        ReleaseHttp http=new ReleaseHttp(curl,ca,new ReleaseHttp.Route(){
            public boolean valid(){return true;}
            public List<String> binding(){return Collections.emptyList();}
        },new InternetUsage());
        assert Arrays.equals(http.notes("1.19.8",GO),file);
        int end=file.length-1;
        assert new String(Files.readAllBytes(log.toPath()),"US-ASCII").equals(
            "0-263 github.com\n0-263 release-assets.githubusercontent.com\n"
            +"264-"+end+" github.com\n264-"+end+" release-assets.githubusercontent.com\n");
        for(File f:dir.listFiles())f.delete();
        dir.delete();
    }
}
