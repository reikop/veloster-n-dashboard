"""Phone destination preview, no PAN session or vehicle command."""
from pathlib import Path
import sys
from base64 import b64encode
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from build import PUBLIC
from webapp import bundle, receipt_worker, home_assets
html=bundle(PUBLIC)
assert html.count("preview=false")==1
html=html.replace("preview=false","preview=true").replace("__PAN_SESSION__","").replace("__LOCAL_URL__","")
html=html.replace('<title>N Drive</title>', '<title>N Drive · 미리보기</title>')
html=html.replace('<link rel="manifest" href="./n-web.webmanifest">','')
for name,data in home_assets().items():
    if name.endswith('.png'):
        html=html.replace('./'+name, 'data:image/png;base64,'+b64encode(data).decode())
start=html.index("async function local(")
end=html.index("let checking=",start)
html=html[:start]+html[end:]
html=html.replace("preview?'DEMO':await local('/destination',body)","'DEMO'").replace("await local('/status')","'DEMO'")
html=html.replace("// PREVIEW_CIRCUIT", """
    const period=98400,elapsed=performance.now()+40500,ms=Math.floor(elapsed%period);
    const lap=8+Math.floor(elapsed/period),g=tracks[selected].gates;
    const row=(n,total,offset)=>{
     const a=Math.round(total*g[0]/100000)+offset,b=Math.round(total*g[1]/100000)-offset;
     return [n,total,a,b-a,total-b];
    };
    const recent=[98400,99462,98890,100647,99142].map((t,i)=>row(lap-i-1,t,[0,-350,512,137,-490][i]));
    const bestRow=row(2,98149,170),now=row(lap,period,0);
    const position=Math.round(100000*ms/period);
    const peaks=n=>tracks[selected].bends.map(([a,b],i)=>{
     const peak=70+(i*11)%52+Math.round(6*Math.sin(i+n*1.6));
     return n<lap||position>=b?peak:position<a?-1:Math.round(peak*Math.min(1,.5+(position-a)/(b-a)));
    });
    data={state:'timing',index:selected,age:0,lap,ms,best:98149,last:98400,delta:Math.round(ms*.00255),
     position,cornerG:[peaks(lap),peaks(lap-1),peaks(lap-2)],top:151,lastTop:176,recent,bestRow,
     crossings:[now[2],now[2]+now[3]].map(t=>t<=ms?t:-1),
     sectorBest:[2,3,4].map(i=>Math.min(...[bestRow,...recent].map(r=>r[i])))};
""")
html=html.replace("// PREVIEW_ONLY", """
  if(preview){
   const reading=t=>{
    const phase=(t+4.25)%12,gear=phase<5?3:4;
    const speed=phase<7?79+phase*10:149-(phase-7)*14;
    const rpm=Math.round(speed*(gear===3?48:35));
    const throttle=52+33*Math.cos(t/5);
    return [Math.round(speed),rpm,gear,throttle/90,
      Math.round(97+2*Math.sin(t/26)),Math.round(91+Math.sin(t/18)),Math.round(throttle),Math.max(0,24-throttle/2),45*Math.sin(t/3),.32*Math.sin(t/4),.18*Math.cos(t/3),
      23,38,14.17,83,48,166,273,34,34,33,33,0,0,0,...Array(4).fill(Math.round(speed)),
      Math.max(0,Math.min(15,Math.floor((rpm-4500)/100)+1)),0,6000];
   };
   const now=performance.now();
   if(!samples.length)for(let j=1200;j>0;j--)samples.push({t:now-j*250,v:reading(now/1000-j/4)});
   const demo=()=>{receive(reading(performance.now()/1000),'예시 데이터');link.timer=setTimeout(demo,120)};
   demo();return;
  }
""")
assert "/circuit" not in html and "/odometer" not in html and "/live" not in html
assert "local('/" not in html and "/destination" not in html and "/sample" not in html
# The standalone file has no listener. Use exactly the same worker offline.
worker=receipt_worker(PUBLIC).decode('utf-8')
assert '</script' not in worker.lower()
notices=(PUBLIC / 'third_party/receipt/NOTICES.txt').read_text()
html=html.replace('</body>', '<script type="text/plain" id="receiptWorker">'+worker+
                  '</script><script type="text/plain" id="receiptLicenses">'+notices+'</script></body>')
Path(sys.argv[1]).write_text(html)
