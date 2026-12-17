"""Exercise the Java-generated script against in-memory shell doubles, never host settings."""
import subprocess
import sys
import unittest
from pathlib import Path
HOST=Path(sys.argv.pop(1))

DOUBLES=r'''
ip() {
  case "$1 $2" in
    "route show") printf '%s\n' "$ROUTES";;
    "route add"|"route del") echo "ROUTE $*";;
    *) return 1;;
  esac
}
iptables() {
  if [ "$1" = -I ]; then
    count=$((count+1))
    if [ "$count" = "$FAIL" ]; then return 1; fi
  fi
  echo "RULE $*"
}
getprop() {
  if [ "$1" = net.dnschange ]; then echo 3; else echo "$dns"; fi
}
setprop() {
  echo "SET $*"
  if [ "$1" = net.dns1 ]; then dns=$2; fi
}
read() {
  if [ "$SWAP" = 1 ]; then dns=192.168.0.1; fi
  builtin read "$@"
}
count=0
dns=10.0.0.7
'''
class NetTests(unittest.TestCase):
    def check_plan(self,route='0',routes='',fail=0,swap=0):
        s=subprocess.check_output(['java','-cp',str(HOST),'com.veloster.dashboard.AutoCheck',route],text=True)
        self.assertTrue(s.startswith('PATH=/system/bin:/system/xbin\n'))
        commands=DOUBLES+s.replace('PATH=/system/bin:/system/xbin','PATH=/nonexistent',1)
        r=subprocess.run(['/bin/bash','--noprofile','--norc','-c',commands],input='hold\n',text=True,
            env=dict(ROUTES=routes,FAIL=str(fail),SWAP=str(swap)),timeout=3,capture_output=True)
        self.assertEqual(r.stderr,'')
        lines=r.stdout.splitlines()
        added=[x[8:] for x in lines if x.startswith('RULE -I ')]
        removed=[x[8:] for x in lines if x.startswith('RULE -D ')]
        self.assertEqual(added,removed[::-1])
        self.assertTrue(all('--comment nwebabcdef09' in x and 'bt-pan' in x for x in added))
        self.assertEqual(lines[-1],'NWEB_CLEAN')
        self.assertEqual(r.returncode==0,'NWEB_ACTIVE' in lines)
        return r.stdout
    def test_add_and_restore(self):
        for route in ('0','1'):
            s=self.check_plan(route)
            self.assertIn('NWEB_ACTIVE',s)
            self.assertIn('route add default via 172.20.10.1 dev bt-pan metric 600',s)
            self.assertIn('route del default via 172.20.10.1 dev bt-pan metric 600',s)
            self.assertIn('SET net.dns1 172.20.10.1',s)
            self.assertIn('SET net.dns1 10.0.0.7',s)
    def test_existing_pan(self):
        s=self.check_plan('1','default via 172.20.10.1 dev bt-pan  metric 55 ')
        self.assertIn('NWEB_ACTIVE',s)
        self.assertNotIn('ROUTE ',s)
    def test_conflict(self):
        for routes in ('default dev usb0','default via 172.20.10.1 dev bt-pan\ndefault dev wlan0'):
            s=self.check_plan(routes=routes)
            for x in ('NWEB_ACTIVE','SET ','ROUTE '):self.assertNotIn(x,s)
    def test_external_dns_preserved(self):
        s=self.check_plan(swap=1)
        self.assertEqual(s.count('SET net.dns1 '),1)
        self.assertIn('NWEB_ACTIVE',s)
    def test_partial_failure(self):
        for i in range(1,8):
            s=self.check_plan(fail=i)
            self.assertNotIn('NWEB_ACTIVE',s)
            self.assertEqual(s.count('RULE -D '),i-1)
    def test_sharing_lease(self):
        s=self.check_plan('mdns')
        self.assertEqual(s.count("RULE -I "),4)
        self.assertEqual(s.count("--sport 5353 --dport 5353"),8)
        for addr in ('224.0.0.251','172.20.10.2'):
            self.assertIn('DYNAMIC_IN -i bt-pan -s 172.20.10.1 -d '+addr+' -p udp',s)
        for addr in ('224.0.0.251','172.20.10.1'):
            self.assertIn('DYNAMIC_OUT -o bt-pan -s 172.20.10.2 -d '+addr+' -p udp',s)
        for x in ('tcp','SET ','ROUTE ','rmnet0'):self.assertNotIn(x,s)
        for i in range(1,5):self.assertNotIn('NWEB_ACTIVE',self.check_plan('mdns',fail=i))
        for route in ('dhcp','0','1','2','-1'):self.assertNotIn("5353",self.check_plan(route))
    def test_two_networks(self):
        s=self.check_plan('2')
        self.assertIn('NWEB_ACTIVE',s)
        self.assertIn('-d 20.200.245.247 -p tcp --dport 443',s)
        self.assertIn('-d 185.199.108.133 -p tcp --dport 443',s)
        self.assertIn('-d 172.67.219.183 -p tcp --dport 443',s)
        for x in ('--dport 80','--dport 53','SET ','ROUTE ','rmnet0'):self.assertNotIn(x,s)
    def test_local_only(self):
        for route in ('dhcp','-1','-2'):
            s=self.check_plan(route)
            self.assertIn('NWEB_ACTIVE',s)
            for x in ('--dport 443','--dport 53','SET ','ROUTE '):self.assertNotIn(x,s)
            self.assertEqual(s.count('RULE -I '),2 if route=='dhcp' else 6)
            if route!='dhcp':self.assertIn('-s 172.20.10.1 -d 172.20.10.2 -p udp --dport 8787',s)
if __name__=='__main__':unittest.main()
