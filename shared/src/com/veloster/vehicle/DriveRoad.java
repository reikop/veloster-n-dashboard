package com.veloster.vehicle;

/** An open road, in metres east and north of A. Never wrap B back to A. */
final class DriveRoad {
    static final DriveRoad[] ALL=load();
    private static DriveRoad[] load(){
        DriveRoad[] roads=new DriveRoad[DriveData.ROWS.length];
        for(int i=0;i<roads.length;i++)roads[i]=new DriveRoad(DriveData.ROWS[i]);
        return roads;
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
    private DriveRoad(String row){
        String[] f=row.split("[|]");
        id=f[10];name=f[0];region=f[1];start=f[2];end=f[3];road=f[4];
        metres=Integer.parseInt(f[5]);
        lat=Integer.parseInt(f[6])/1e5;lon=Integer.parseInt(f[7])/1e5;
        east=111320*Math.cos(Math.toRadians(lat));
        String[] points=f[8].split(",");
        int n=points.length/2;
        x=new float[n];y=new float[n];along=new double[n];
        String[] gates=f[9].split(",");
        boundaries=new int[gates.length+2];
        for(int i=0;i<gates.length;i++)boundaries[i+1]=Integer.parseInt(gates[i]);
        boundaries[boundaries.length-1]=n-1;
        for(int i=0;i<n;i++){
            x[i]=(float)(Integer.parseInt(points[2*i+1])*east/1e5);
            y[i]=Integer.parseInt(points[2*i])*1.1054f;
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
