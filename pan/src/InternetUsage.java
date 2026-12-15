package com.veloster.dashboard;

import java.io.*;
import java.util.Locale;

/** One phone connection. Only the external HTTP client feeds this meter.
 * Count headers and payloads, including redirects and partially received files.
 * Local web traffic, DNS, TLS and network framing are outside this estimate. */
final class InternetUsage {
    private long received,sent;
    synchronized long[] snapshot(){return new long[]{received,sent};}
    // Count the GET once when its first response byte arrives, including errors.
    // Some curl versions report zero for size_request even for a successful GET.
    InputStream count(InputStream source,final int requestBytes){
        return new FilterInputStream(source){
            private boolean started;
            private void add(int count){
                if(count<=0)return;
                synchronized(InternetUsage.this){
                    if(!started){sent+=requestBytes;started=true;}
                    received+=count;
                }
            }
            public int read()throws IOException{
                int b=in.read();
                if(b!=-1)add(1);
                return b;
            }
            public int read(byte[] dst,int start,int length)throws IOException{
                int n=in.read(dst,start,length);
                add(n);
                return n;
            }
        };
    }
    static String format(long n){
        if(n<0)return "—";
        if(n<1000)return n+" B";
        if(n<999950)return String.format(Locale.US,"%.1f KB",n/1000.0);
        if(n<999995000)return String.format(Locale.US,"%.2f MB",n/1000000.0);
        return String.format(Locale.US,"%.2f GB",n/1000000000.0);
    }
}
