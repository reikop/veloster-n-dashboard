package com.veloster.dashboard;

import java.util.ArrayList;

/** Bounded JSN network session. Only validated numeric inputs enter the fixed command template. */
final class NetPlan {
    private NetPlan(){}
    /** reikop.io behind Cloudflare, for the web app's address lookup (where.php). */
    static final String SITE="172.67.219.183";
    static boolean ipv4(String value){return PanAddress.ipv4(value);}
    static String plan(String iface,PanAddress p,int route,String advertised,String systemDns,String tag){
        if(!PanAddress.pan(iface)||!tag.matches("nweb[0-9a-f]{8}")||iface.length()>15||
           (p!=null&&!p.name.equals(iface)))throw new IllegalArgumentException();
        final String in="DYNAMIC_IN -i "+iface, out="DYNAMIC_OUT -o "+iface;
        ArrayList<String> rules=new ArrayList<String>();
        rules.add(in+" -p udp --sport 67 --dport 68");
        rules.add(out+" -p udp --sport 68 --dport 67");
        String via=null,dns=null;
        if(p!=null){
            String local=p.local.getHostAddress(), peer=p.gateway.getHostAddress();
            // The integrated listener is reachable only by the tethering peer.
            rules.add(in+" -s "+peer+" -d "+local+" -p tcp --dport 8787");
            rules.add(out+" -s "+local+" -d "+peer+" -p tcp --sport 8787");
            // WebRTC data channel (ICE, DTLS, SCTP) on the same port number.
            rules.add(in+" -s "+peer+" -d "+local+" -p udp --dport 8787");
            rules.add(out+" -s "+local+" -d "+peer+" -p udp --sport 8787");
            if(route==2){
                for(String peerIp:new String[]{"20.200.245.247","185.199.108.133",SITE})
                    rules.add(out+" -s "+local+" -d "+peerIp+" -p tcp --dport 443");
            }else if(route==0||route==1){
                via="default via "+peer+" dev "+iface+" metric 600";
                dns=ipv4(advertised)?advertised:ipv4(systemDns)?systemDns:peer;
                for(String protocol:new String[]{"udp","tcp"})
                    rules.add(out+" -s "+local+" -d "+dns+" -p "+protocol+" --dport 53");
                rules.add(out+" -s "+local+" -p tcp --dport 443");
            }
        }
        return script(rules,via,dns,tag,p);
    }
    // A separate, optional lease. Its failure or removal cannot change OTA, DHCP or HTTP rules.
    static String mdns(PanAddress p,String tag){
        if(p==null||!PanAddress.pan(p.name)||p.name.length()>15||!tag.matches("nweb[0-9a-f]{8}"))
            throw new IllegalArgumentException();
        String local=p.local.getHostAddress(),phone=p.gateway.getHostAddress();
        String in="DYNAMIC_IN -i "+p.name+" -s "+phone+" -d ";
        String out="DYNAMIC_OUT -o "+p.name+" -s "+local+" -d ";
        String udp=" -p udp --sport 5353 --dport 5353";
        ArrayList<String> rules=new ArrayList<String>();
        rules.add(in+Mdns.GROUP+udp);rules.add(in+local+udp);
        rules.add(out+Mdns.GROUP+udp);rules.add(out+phone+udp);
        return script(rules,null,null,tag,p);
    }
    private static String script(ArrayList<String> rules,String via,String dns,String tag,PanAddress p){
        // Existing DEFENSE accepts established replies. Do not change INPUT/OUTPUT policy or forwarding.
        StringBuilder s=new StringBuilder("PATH=/system/bin:/system/xbin\nexport PATH\n");
        s.append("cleanup() {\ntrap - EXIT HUP INT TERM\nfailed=0\n");
        if(dns!=null){
            s.append("if [ \"$changed\" = 1 ] && [ \"$(getprop net.dns1)\" = ").append(dns)
             .append(" ]; then setprop net.dns1 \"$old\" || failed=1; bump; fi\n");
        }
        if(via!=null)s.append("if [ \"$added\" = 1 ]; then ip route del ").append(via).append(" || failed=1; fi\n");
        String suffix=" -m comment --comment "+tag+" -j ACCEPT";
        for(int i=rules.size()-1;i>=0;i--)
            s.append("if [ \"$r").append(i).append("\" = 1 ]; then iptables -D ").append(rules.get(i)).append(suffix).append(" || failed=1; fi\n");
        s.append("[ \"$failed\" = 0 ] && echo NWEB_CLEAN\n}\n");
        s.append("bump() { n=$(getprop net.dnschange); case \"$n\" in ''|*[!0-9]*) n=0;; esac; setprop net.dnschange \"$((n+1))\"; }\n");
        s.append("trap cleanup EXIT\ntrap 'exit 1' HUP INT TERM\n");
        for(int i=0;i<rules.size();i++)
            s.append("iptables -I ").append(rules.get(i)).append(suffix).append(" || exit 1\nr").append(i).append("=1\n");
        if(via!=null){
            s.append("routes=$(ip route show exact 0.0.0.0/0) || exit 1\n");
            // Re-read after the preceding session withdrew its own temporary route.
            s.append("if [ -z \"$routes\" ]; then\nip route add ").append(via).append(" || exit 1\nadded=1\nelse\n");
            s.append("case \"$routes\" in *'\n'*) exit 1;; esac\nset -f\nset -- $routes\n");
            s.append("[ \"$1 $2 $3 $4 $5\" = \"default via ").append(p.gateway.getHostAddress()).append(" dev ").append(p.name).append("\" ] || exit 1\nfi\n");
        }
        if(dns!=null){
            s.append("old=$(getprop net.dns1) || exit 1\nif [ \"$old\" != ").append(dns).append(" ]; then\n");
            s.append("setprop net.dns1 ").append(dns).append(" || exit 1\nchanged=1\nbump\nfi\n");
        }
        // Owner pipe closed on app death. Lack of a keepalive also stops the helper.
        return s.append("echo NWEB_ACTIVE\nwhile read -t 25 word; do [ \"$word\" = hold ] || break; done\n").toString();
    }
}
