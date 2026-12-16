package com.veloster.dashboard;

/** Identity of one selected Bluetooth tethering connection, never exported to the web.
 * A new lease gets a new instance even if the next hotspot reuses both IPs. */
final class PanPeer {
    private final String phone;
    private final PanAddress address;

    PanPeer(String selected,PanAddress lease){
        phone=selected;address=lease;
    }

    boolean matches(String selected,PanAddress current){
        return phone!=null&&!phone.isEmpty()&&phone.equals(selected)&&address!=null&&address.same(current);
    }

    boolean allows(PanPeer active,String selected,PanAddress current,boolean bonded,
                   int count,String onlyPeer,boolean connected){
        return active==this&&matches(selected,current)&&bonded&&connected&&count==1&&phone.equals(onlyPeer);
    }
}
