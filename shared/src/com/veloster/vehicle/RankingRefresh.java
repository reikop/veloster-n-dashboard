package com.veloster.vehicle;

/** The PAN service supplies a non-blocking wakeup while its route is available.
 * Failed reads are retried by the normal link tick, never by a draw call. */
public final class RankingRefresh {
    private static volatile Runnable wakeup;
    public static void connected(Runnable callback){wakeup=callback;}
    private long retryAt;
    void reset(){retryAt=0;}
    void request(){
        reset();
        Runnable callback=wakeup;
        if(callback!=null)callback.run();
    }
    boolean due(long now){return now>=retryAt;}
    void failed(long now){retryAt=now+30000;}
    String message(){
        if(wakeup==null)return "인터넷 연결 시 갱신";
        return retryAt==0?"순위 불러오는 중…":"순위 조회 실패 · 다시 시도합니다";
    }
}
