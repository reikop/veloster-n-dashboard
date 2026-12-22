package com.veloster.vehicle;

/** An open road, in metres east and north of A. Never wrap B back to A. */
final class DriveRoad {
    // The ranking poll and off-course GPS fixes need only the catalogue. Skip the long
    // coordinate field altogether until a map or a nearby fix asks for that road.
    static final Info[] LIST=catalogue();
    private static Info[] catalogue(){
        Info[] list=new Info[DriveData.ROWS.length];
        for(int i=0;i<list.length;i++)list[i]=new Info(DriveData.ROWS[i]);
        Info.ready=true;
        return list;
    }
    static final class Info {
        // Closing a circuit before the first fix should not load the road catalogue.
        private static volatile boolean ready;
        static void releaseIfLoaded(){
            if(ready)DriveRoad.releasePaths();
        }
        final String id,name,region,start,end,road;
        final int metres,gateCount;
        final double lat,lon;
        private final String row;
        private final int first,last;
        private volatile DriveRoad loaded;
        Info(String row){
            this.row=row;
            int cut=0;
            for(int i=0;i<8;i++)cut=row.indexOf('|',cut)+1;
            first=cut;
            int idAt=row.lastIndexOf('|');
            last=row.lastIndexOf('|',idAt-1);
            String[] f=row.substring(0,first-1).split("[|]");
            id=row.substring(idAt+1);name=f[0];region=f[1];start=f[2];end=f[3];road=f[4];
            metres=Integer.parseInt(f[5]);
            lat=Integer.parseInt(f[6])/1e5;lon=Integer.parseInt(f[7])/1e5;
            int gates=3; // first and last plus the first interior gate
            for(int i=last+1;i<idAt;i++)if(row.charAt(i)==',')gates++;
            gateCount=gates;
        }
        boolean near(double y,double x){return Math.abs(y-lat)<=.11&&Math.abs(x-lon)<=.15;}
        DriveRoad path(){
            DriveRoad value=loaded;
            if(value!=null)return value;
            synchronized(this){
                if(loaded==null)loaded=new DriveRoad(this);
                return loaded;
            }
        }
    }
    static synchronized void releasePaths(){
        for(Info info:LIST)synchronized(info){info.loaded=null;}
    }
    static synchronized void prepareNear(double lat,double lon){
        for(Info info:LIST)if(info.near(lat,lon))info.path();
    }
    final String id,name,region,start,end,road;
    final int metres;
    final double lat,lon,east;
    final float[] x,y;
    final double[] along;
    final int[] boundaries; // A, interior gates, B. Sector IDs stay fixed in both directions.
    static final class Position {
        float x,y;
        double metres;
    }
    // Generated rows contain signed decimal offsets. Read the thousands of coordinates
    // in place to avoid making one String per number at the first GPS fix.
    private static int coordinate(String s,int start,int end){
        boolean negative=s.charAt(start)=='-';
        if(negative)start++;
        if(start>=end)throw new NumberFormatException();
        int n=0;
        for(int i=start;i<end;i++){
            int d=s.charAt(i)-'0';
            if(d<0||d>9)throw new NumberFormatException();
            n=n*10+d;
        }
        return negative?-n:n;
    }
    private DriveRoad(Info info){
        id=info.id;name=info.name;region=info.region;start=info.start;end=info.end;road=info.road;
        metres=info.metres;lat=info.lat;lon=info.lon;
        east=111320*Math.cos(Math.toRadians(lat));
        String points=info.row;
        int fields=1;
        for(int i=info.first;i<info.last;i++)if(points.charAt(i)==',')fields++;
        int n=fields/2;
        x=new float[n];y=new float[n];along=new double[n];
        String[] gates=points.substring(info.last+1,points.lastIndexOf('|')).split(",");
        boundaries=new int[gates.length+2];
        for(int i=0;i<gates.length;i++)boundaries[i+1]=Integer.parseInt(gates[i]);
        boundaries[boundaries.length-1]=n-1;
        int startAt=info.first;
        for(int i=0;i<n;i++){
            int comma=points.indexOf(',',startAt);
            int endAt=i==n-1?info.last:points.indexOf(',',comma+1);
            x[i]=(float)(coordinate(points,comma+1,endAt)*east/1e5);
            y[i]=coordinate(points,startAt,comma)*1.1054f;
            startAt=endAt+1;
            if(i>0)along[i]=along[i-1]+Math.hypot(x[i]-x[i-1],y[i]-y[i-1]);
        }
        // Match the original road length after coordinate quantisation.
        double scale=metres/along[n-1];
        for(int i=1;i<n;i++)along[i]*=scale;
        along[n-1]=metres;
    }
    int sector(double distance,boolean reverse){
        for(int k=1;k<boundaries.length-1;k++){
            double gate=along[boundaries[k]];
            // A point at a gate enters the next sector in the travel direction.
            if(reverse?distance<=gate+.001:distance<gate-.001)return k-1;
        }
        return boundaries.length-2;
    }
    double sectorLeft(double distance,int index,boolean reverse){
        double target=along[boundaries[reverse?index:index+1]];
        return Math.abs(target-distance);
    }
    double courseLeft(double distance,boolean reverse){
        return reverse?distance:metres-distance;
    }
    /** Heading-up display geometry. Distances stay on the original open polyline.
     * Like the circuit camera, look down a short chord and foreshorten the distant road.
     * Keep both sides of a hairpin in frame, even when the road doubles back. */
    static final class Ahead {
        static final int RANGE=200,STEP=2,TAIL=30;
        private static final int N=(RANGE+TAIL)/STEP+3;
        final float[] x=new float[N],y=new float[N],nx=new float[N],ny=new float[N];
        int size,origin;
        double start,end;
        private final Position a=new Position(),b=new Position(),c=new Position();
        private static void sample(DriveRoad road,double metres,Position out){
            double s=Math.max(0,Math.min(road.metres,metres));
            int lo=0,hi=road.along.length-1;
            while(hi-lo>1){
                int mid=(lo+hi)/2;
                if(road.along[mid]<=s)lo=mid;else hi=mid;
            }
            double length=road.along[hi]-road.along[lo];
            float u=length>0?(float)((s-road.along[lo])/length):0;
            out.x=road.x[lo]+u*(road.x[hi]-road.x[lo]);
            out.y=road.y[lo]+u*(road.y[hi]-road.y[lo]);
        }
        void project(DriveRoad road,double metres,boolean reverse){
            int sign=reverse?-1:1;
            double tail=Math.min(TAIL,road.courseLeft(metres,!reverse));
            double range=Math.min(RANGE,road.courseLeft(metres,reverse));
            start=metres-sign*tail;end=metres+sign*range;
            sample(road,metres-sign*14,a);sample(road,metres+sign*18,b);
            double heading=Math.atan2(b.y-a.y,b.x-a.x);
            float east=(float)Math.cos(heading),north=(float)Math.sin(heading);
            sample(road,metres,c);
            origin=(int)Math.ceil(tail/STEP);
            size=origin+1+(int)Math.ceil(range/STEP);
            float side=0,front=0,back=0;
            for(int i=0;i<size;i++){
                double d=i==0?start:i==size-1?end:metres+sign*(i-origin)*STEP;
                sample(road,d,a);
                float dx=a.x-c.x,dy=a.y-c.y;
                float z=east*dx+north*dy,k=190/(190+Math.max(-60,z));
                x[i]=(north*dx-east*dy)*k;y[i]=-z*k*.84f;
                side=Math.max(side,Math.abs(x[i]));
                front=Math.max(front,-y[i]);back=Math.max(back,y[i]);
            }
            // The map has 416 x 184 usable pixels, with room for the end and car markers.
            float scale=Math.min(1.55f,Math.min(202/Math.max(1,side),178/Math.max(1,front+back)));
            float base=Math.min(313-back*scale,Math.max(262,135+front*scale));
            for(int i=0;i<size;i++){
                int l=Math.max(0,i-1),h=Math.min(size-1,i+1);
                float dx=x[h]-x[l],dy=y[h]-y[l];
                float half=Math.max(4,Math.min(13,7*scale*(1+y[i]/159.6f)));
                float k=half/Math.max(.001f,(float)Math.hypot(dx,dy));
                nx[i]=-dy*k;ny[i]=dx*k;
            }
            for(int i=0;i<size;i++){x[i]=242+x[i]*scale;y[i]=base+y[i]*scale;}
        }
    }

    /** Project onto an actual road segment. Suppress distant or imprecise fixes. */
    boolean locate(double latitude,double longitude,float accuracy,Position point){
        if(accuracy>50)return false;
        double px=(longitude-lon)*east,py=(latitude-lat)*110540,best=50*50;
        boolean found=false;
        for(int i=1;i<x.length;i++){
            double dx=x[i]-x[i-1],dy=y[i]-y[i-1],len=dx*dx+dy*dy;
            if(len==0)continue;
            double u=Math.min(1,Math.max(0,((px-x[i-1])*dx+(py-y[i-1])*dy)/len));
            double a=x[i-1]+u*dx,b=y[i-1]+u*dy,d=(px-a)*(px-a)+(py-b)*(py-b);
            if(d<best){
                best=d;point.x=(float)a;point.y=(float)b;
                point.metres=along[i-1]+u*(along[i]-along[i-1]);
                found=true;
            }
        }
        return found;
    }
}
