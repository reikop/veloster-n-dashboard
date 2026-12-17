// Offline art step, never run on the head unit or during an APK build.
// With Chrome and playwright-core available: node scripts/bake_racer.cjs
// Keep the static dial artwork and the independent 10 ms lamp/needle tracks
// from N Drive. The Android app only has to decode the dials it is showing.
const {chromium}=require('playwright-core')
const fs=require('node:fs'),path=require('node:path'),os=require('node:os')
const assert=require('node:assert/strict')
const root=path.resolve(__dirname,'..'),target=path.join(root,'apps/dashboard/assets/racer')
const work=fs.mkdtempSync(path.join(os.tmpdir(),'racer-'))
async function main(){
 const html=path.join(work,'preview.html')
 require('node:child_process').execFileSync('python3',['-B',path.join(root,'webapp/tests/preview.py'),html])
 const source=fs.readFileSync(html,'utf8'),marker='return {reconnect(){'
 assert.equal(source.split(marker).length,2)
 const browser=await chromium.launch({channel:'chrome',headless:true})
 try{
  const page=await browser.newPage({deviceScaleFactor:1})
  await page.route('**/*',route=>route.request().url()==='https://local.test/'?
   route.fulfill({contentType:'text/html',body:source.replace(marker,'window.bake={renderer,catalog,products,sequence};'+marker)}):route.abort())
  await page.goto('https://local.test/')
  const data=await page.evaluate(async()=>{
   const {renderer,catalog,products,sequence}=window.bake
   await document.fonts.load('700 16px Chakra')
   await Promise.all([...document.querySelectorAll('img[id^=rim-]')].map(el=>el.decode()))
   const canvas=document.createElement('canvas')
   const size=460,radius=size/2
   canvas.width=canvas.height=size
   const c=canvas.getContext('2d',{alpha:false}),art=renderer(c,[],[]),plates={}
   for(let product=0;product<products.length;product++)for(let variant=0;variant<products[product].variants.length;variant++){
    for(const night of [0,1])for(const m of catalog[product]){
     // N2+ uses the same TEMP. dial for both fluids.
     const id=product===3&&m.i===5?4:m.i
     const key=[product,variant,night,id,Math.round(m.hi*10)].join('_')
     if(plates[key])continue
     c.fillStyle='black';c.fillRect(0,0,size,size)
     art.plate(radius,radius,radius,m,{product,variant,night})
     plates[key]=canvas.toDataURL('image/webp',.94).split(',')[1]
    }
   }
   const motion=[]
   for(const cfg of [{product:0,sequence:'A'},{product:0,sequence:'B'},{product:3}]){
    for(const end of [false,true]){
     const frames=[]
     for(let k=0;k<500;k++){
      const f=sequence(cfg,end,k/100)
      if(!f)break
      frames.push(...[f.needle,f.light,f.beam,f.warn,f.peak].map(v=>Math.round(255*v)))
     }
     const count=frames.length/5
     if(!count||count>=500)throw Error('Invalid ceremony')
     motion.push(count>>8,count&255,...frames)
    }
   }
   return {plates,motion}
  })
  fs.mkdirSync(target,{recursive:true})
  for(const [name,base64] of Object.entries(data.plates)){
   const bytes=Buffer.from(base64,'base64')
   // Retain only the opaque VP8 frame for the API 17 decoder.
   assert.equal(bytes.toString('ascii',8,12),'WEBP')
   let pos=12
   while(pos+8<=bytes.length&&bytes.toString('ascii',pos,pos+4)!=='VP8 ')
    pos+=8+((bytes.readUInt32LE(pos+4)+1)&~1)
   assert.equal(bytes.toString('ascii',pos,pos+4),'VP8 ')
   const out=Buffer.concat([bytes.subarray(0,12),bytes.subarray(pos,pos+8+((bytes.readUInt32LE(pos+4)+1)&~1))])
   out.writeUInt32LE(out.length-8,4)
   fs.writeFileSync(path.join(target,name+'.webp'),out)
  }
  fs.writeFileSync(path.join(target,'motion.bin'),Buffer.from(data.motion))
  console.log(Object.keys(data.plates).length,'plates and six motion tracks')
 }finally{await browser.close()}
}
main().finally(()=>fs.rmSync(work,{recursive:true,force:true}))
