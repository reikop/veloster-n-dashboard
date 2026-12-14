"""Phone destination preview, no PAN session or vehicle command."""
from pathlib import Path
import sys
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from build import PUBLIC
from webapp import bundle
html=bundle(PUBLIC)
assert html.count("preview=false")==1
html=html.replace("preview=false","preview=true").replace("__PAN_SESSION__","").replace("__LOCAL_URL__","")
html=html.replace("VELOSTER N · 모바일","미리보기 · 모바일")
start=html.index("async function local(")
end=html.index("let checking=",start)
html=html[:start]+html[end:]
html=html.replace("preview?'DEMO':await local('/destination',body)","'DEMO'").replace("await local('/status')","'DEMO'")
html=html.replace("// PREVIEW_ONLY", """
  if(preview){
   const reading=t=>{
    const speed=85+23*Math.sin(t/5),throttle=52+33*Math.cos(t/5);
    return [Math.round(speed),Math.round(speed*53),3,throttle/90,
      Math.round(97+2*Math.sin(t/26)),Math.round(91+Math.sin(t/18)),Math.round(throttle)];
   };
   const now=performance.now();
   for(let j=1200;j>0;j--)samples.push({t:now-j*250,v:reading(now/1000-j/4)});
   const demo=()=>{receive(reading(performance.now()/1000),'예시 데이터');link.timer=setTimeout(demo,120)};
   demo();return;
  }
""")
assert "/odometer" not in html and "/live" not in html
assert "local('/" not in html and "/destination" not in html and "/sample" not in html
Path(sys.argv[1]).write_text(html)
