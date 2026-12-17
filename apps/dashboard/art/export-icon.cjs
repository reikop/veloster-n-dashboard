// Artwork export only. The APK and HTML builds use the checked-in PNGs.
// Run with @resvg/resvg-js 2.6.2 available on NODE_PATH.
const {Resvg}=require('@resvg/resvg-js');
const fs=require('node:fs'),path=require('node:path');
const svg=fs.readFileSync(path.join(__dirname,'n-dashboard.svg'),'utf8');
function exportIcon(file,size,source=svg){
 const result=new Resvg(source,{fitTo:{mode:'width',value:size}}).render();
 fs.writeFileSync(path.resolve(__dirname,file),result.asPng());
}
// The API 17 launcher needs its own corners. Phones supply the mask.
const rounded=svg.replace('<rect width="512"', '<clipPath id="s"><rect width="512" height="512" rx="110"/></clipPath><g clip-path="url(#s)"><rect width="512"')
 .replace('</svg>','</g></svg>');
exportIcon('../res/drawable-nodpi/ic_launcher.png',128,rounded);
const web='../../../webapp/assets/';
exportIcon(web+'apple-touch-icon.png',180);
for(const size of [48,192,512])exportIcon(web+'n-web-'+size+'.png',size);
