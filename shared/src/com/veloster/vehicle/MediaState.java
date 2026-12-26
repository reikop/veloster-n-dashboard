package com.veloster.vehicle;

/** Merges partial OEM widget updates. Times are received milliseconds, never extrapolated. */
public final class MediaState {
    public static final String[] ACTIONS={"com.hkmc.audio.usb.widgetupdate","com.hkmc.audio.btaudio.widgetupdate",
        "com.hkmc.audio.ipod.widgetupdate","com.hkmc.dipoaudio.widgetupdate","com.hkmc.gpmaudio.widgetupdate"};
    /** Shared transport rule for the cassette reels and both players' visualizers. */
    static final class Playback {
        private long movingUntil,position=-1,positionAt=-1;
        private int lastPlayState=-1;
        void reset(){movingUntil=0;position=positionAt=-1;lastPlayState=-1;}
        boolean playing(Snapshot track,long now){
            if(track==null){reset();return false;}
            int state=track.playState;
            long pos=track.positionMs,len=track.durationMs;
            boolean bt="Bluetooth".equals(track.source);
            long at=track.timeAgeMs<0?-1:now-track.timeAgeMs;
            // A fresh pause wins. Only advancing timestamps can override a stale Bluetooth pause.
            if((!bt&&state>=0)||(state==0&&lastPlayState!=0)||pos<position||at<0){
                movingUntil=0;
            }else if(position>=0&&pos>position){
                boolean seek=bt&&(at<=positionAt||pos-position>at-positionAt+1500);
                movingUntil=seek?0:at+(bt?3500:1600);
            }
            position=pos;positionAt=at;lastPlayState=state;
            boolean moving=now<movingUntil;
            return (state==1||moving)&&(len<=0||pos<len||bt&&moving&&pos>len);
        }
    }
    private static final String[] SOURCES={"USB","Bluetooth","iPod","CarPlay","Android Auto"};
    private static final int[] MODES={0x31,0x36,0x34,0x73,0x74};
    public static int modeForSource(String source){for(int i=0;i<SOURCES.length;i++)if(SOURCES[i].equals(source))return MODES[i];return -1;}
    // A missing mode reading allows a widget fallback. A known non-music mode (radio) does not.
    static final int UNKNOWN_SOURCE=-2, NO_MEDIA=-1;
    private static final long SETTLE_MS=600,NOTICE_MS=5000;
    private final Track[] tracks=new Track[ACTIONS.length];
    private int active=NO_MEDIA;
    private boolean modeKnown;
    private String announced="";
    private long pendingAt=-1,noticeUntil;
    private long artSerial;

    // Process lifetime, per source. No artwork, audio or track metadata is written to disk.
    private static final Played[] NONE=new Played[0];
    private Played[][] recent;
    public MediaState(){this(true);}
    MediaState(boolean keepRecent){recentEnabled(keepRecent);}
    synchronized void recentEnabled(boolean on){
        if(!on){recent=null;return;}
        if(recent!=null)return;
        recent=new Played[ACTIONS.length][];
        if(active>=0&&tracks[active]!=null)remember(active,tracks[active]);
    }
    /** No dashboard or floating media consumer remains. Release widget artwork as well as metadata. */
    synchronized void releaseTracks(){
        java.util.Arrays.fill(tracks,null);
        active=NO_MEDIA;modeKnown=false;announced="";pendingAt=-1;noticeUntil=0;
    }
    static final class Played {
        final String title,artist,line,time;
        final long duration;
        Played(Track t){
            title=t.title;artist=t.artist;duration=t.duration;
            line=artist.isEmpty()?title:artist+" - "+title;
            time=duration>0?MediaState.time(duration):"--:--";
        }
    }
    private void remember(int source,Track t){
        if(recent==null||t.title.isEmpty())return;
        Played[] old=recent[source]==null?NONE:recent[source];
        Played last=old.length==0?null:old[old.length-1];
        boolean same=last!=null&&last.title.equals(t.title)
                &&(last.artist.equals(t.artist)||last.artist.isEmpty()||t.artist.isEmpty());
        if(same&&last.artist.equals(t.artist)&&last.duration/1000==t.duration/1000)return;
        int n=Math.min(100,old.length+(same?0:1));
        Played[] updated=new Played[n];
        System.arraycopy(old,old.length-n+(same?0:1),updated,0,n-1);
        updated[n-1]=new Played(t);
        recent[source]=updated;
    }
    private static final class Track {
        String title="",artist="",album="";
        boolean artworkDefault;
        int playState=-1;
        long position=-1,duration=-1,timeAt=-1;
        String artworkUri="";byte[] artworkBytes;long artworkRevision;
    }
    public static final class Snapshot {
        public final String source,title,artist,album;
        public final boolean artworkDefault;
        public final long positionMs,durationMs,timeAgeMs;
        public final boolean notice;
        public final long noticeAgeMs,artworkRevision;
        public final String artworkUri;
        public final byte[] artworkBytes;
        public final int playState;
        final Played[] recent;
        private Snapshot(String s,String t,String a,long p,long d,long age,boolean n,long noticeAge,Track track,Played[] history){
            album=track==null?"":track.album;artworkDefault=track!=null&&track.artworkDefault;
            recent=history==null?NONE:history;
            source=s;title=t;artist=a;positionMs=p;durationMs=d;timeAgeMs=age;notice=n;
            noticeAgeMs=noticeAge;artworkRevision=track==null?0:track.artworkRevision;
            artworkUri=track==null?"":track.artworkUri;artworkBytes=track==null?null:track.artworkBytes;
            playState=track==null?-1:track.playState;
        }
        public boolean hasProgress(){return positionMs>=0 && durationMs>0;}
        public float progress(){return hasProgress()?Math.min(1f,positionMs/(float)durationMs):0;}
    }
    /** State-only updates neither invent progress nor trigger a track-change popup. */
    public synchronized void playback(int source,int state){
        if(source<0||source>=tracks.length||state< -1||state>1)return;
        if(tracks[source]==null)tracks[source]=new Track();
        tracks[source].playState=state;
    }
    public synchronized void dismissNotice(){
        if(active>=0&&tracks[active]!=null)announced=active+"\n"+tracks[active].title+"\n"+tracks[active].artist;
        pendingAt=-1;noticeUntil=0;
    }
    public static int source(String action){for(int i=0;i<ACTIONS.length;i++)if(ACTIONS[i].equals(action))return i;return -1;}
    synchronized int selectedSource(){return modeKnown?active:UNKNOWN_SOURCE;}
    public synchronized void mode(int mode){
        if(mode<0){modeKnown=false;return;}
        int next=NO_MEDIA;
        for(int i=0;i<MODES.length;i++)if(mode==MODES[i]){next=i;break;}
        // The first mode report can confirm a track already received from the same source.
        if(active!=next){
            active=next;pendingAt=-1;noticeUntil=0;announced="";
            if(next>=0){tracks[next]=new Track();tracks[next].artworkRevision=++artSerial;}
        }
        modeKnown=true;
    }
    private static String clean(String value){
        if(value==null)return "";
        StringBuilder b=new StringBuilder();
        for(int i=0;i<value.length() && b.length()<256;i++){
            char c=value.charAt(i);b.append(Character.isISOControl(c)?' ':c);
        }
        return b.toString().trim();
    }
    public synchronized void update(int source,boolean hasTitle,String title,boolean hasArtist,String artist,
            boolean hasPosition,long position,boolean hasDuration,long duration,boolean invisible,long now){
        if(source<0 || source>=tracks.length)return;
        Track t=tracks[source];if(t==null)tracks[source]=t=new Track();
        if(invisible){
            tracks[source]=new Track();
            if(active==source){if(!modeKnown)active=-1;pendingAt=-1;noticeUntil=0;announced="";}
            return;
        }
        String before=t.title+"\n"+t.artist;
        if(hasTitle){
            String next=clean(title);
            if(!t.title.equals(next)){
                // A new track must not inherit the previous track's elapsed time or artist.
                t.position=-1;t.duration=-1;t.timeAt=-1;
                t.artworkUri="";t.artworkBytes=null;t.artworkRevision=++artSerial;
                t.album="";t.artworkDefault=false;
                if(!hasArtist)t.artist="";
            }
            t.title=next;
        }
        if(hasArtist)t.artist=clean(artist);
        if(hasPosition){t.position=position>=0?position:-1;t.timeAt=now;}
        if(hasDuration)t.duration=duration>0?duration:-1;
        boolean switched=!modeKnown && hasTitle && t.title.length()>0 && active!=source;
        if(switched)active=source;
        if(active==source){
            if(hasTitle||hasArtist||hasDuration)remember(source,t);
            if(t.title.length()==0){pendingAt=-1;noticeUntil=0;announced="";}
            else if(switched || !before.equals(t.title+"\n"+t.artist))pendingAt=now;
        }
    }
    synchronized void bluetoothAlbum(String title,String artist,String value){
        if(active!=1)return;
        Track t=tracks[active];
        if(t!=null&&t.album.isEmpty()&&t.title.equals(title)&&t.artist.equals(artist))album(active,value);
    }
    synchronized void album(int source,String value){
        if(source<0||source>=tracks.length||tracks[source]==null)return;
        Track t=tracks[source];
        String next=clean(value);
        if(next.isEmpty()||"<unknown>".equalsIgnoreCase(next))return;
        if(!t.album.isEmpty()&&!t.album.equalsIgnoreCase(next)){
            // Two different albums may contain a track with the same title.
            t.artworkUri="";t.artworkBytes=null;t.artworkRevision=++artSerial;t.artworkDefault=false;
        }
        t.album=next;
    }
    public synchronized void artwork(int source,boolean hasUri,String uri,byte[] bytes,boolean clear){
        if(source<0||source>=tracks.length)return;
        Track t=tracks[source];if(t==null)tracks[source]=t=new Track();
        if(clear){t.artworkDefault=true;t.artworkUri="";t.artworkBytes=null;t.artworkRevision=++artSerial;return;}
        if(bytes!=null && bytes.length>0 && bytes.length<=2*1024*1024){
            t.artworkDefault=false;
            if(!java.util.Arrays.equals(t.artworkBytes,bytes)){
                t.artworkBytes=bytes.clone();t.artworkUri="";t.artworkRevision=++artSerial;
            }
        }else if(hasUri){
            String next=uri==null||uri.length()>2048?"":uri.trim();
            if(source==2 && "image".equals(next))next="/data/data/com.daudio.av.app.ipodmusic/files/image";
            if(source==3 && "artwork_update".equals(next))next="/data/data/com.daudio.app.dipo/files/image";
            if(source==4 && "/data/data/com.google.android.projection.sink/files/gpm_artwork".equals(next))next="/data/data/com.google.android.projection.sink/files/image";
            // OEM reuses the same image pathname for subsequent covers.
            t.artworkDefault=next.isEmpty();t.artworkUri=next;t.artworkBytes=null;t.artworkRevision=++artSerial;
        }
    }
    private static final Snapshot EMPTY=new Snapshot("","","",-1,-1,-1,false,0,null,null);
    /** Advance title settling on every page without allocating a snapshot just to check the banner. */
    synchronized boolean notice(long now){
        if(active<0)return false;
        Track t=tracks[active];
        if(pendingAt>=0 && now-pendingAt>=SETTLE_MS){
            String key=active+"\n"+t.title+"\n"+t.artist;
            if(!announced.equals(key)){announced=key;noticeUntil=pendingAt+SETTLE_MS+NOTICE_MS;}
            pendingAt=-1;
        }
        return t.title.length()>0 && now<noticeUntil;
    }
    public synchronized Snapshot snapshot(long now){
        if(active<0)return EMPTY;
        Track t=tracks[active];
        return new Snapshot(SOURCES[active],t.title,t.artist,t.position,t.duration,
            t.timeAt<0?-1:Math.max(0,now-t.timeAt),notice(now),
            Math.max(0,now-(noticeUntil-NOTICE_MS)),t,recent==null?null:recent[active]);
    }
    public static String time(long ms){
        if(ms<0)return "—";
        long seconds=ms/1000;return seconds/60+":"+(seconds%60<10?"0":"")+seconds%60;
    }
}
