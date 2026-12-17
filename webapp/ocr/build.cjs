// Build separately from the APK. No network is used at scan time.
const fs=require('node:fs'),path=require('node:path'),crypto=require('node:crypto');
const {buildSync}=require('esbuild'),{gzipSync}=require('fflate');
const out=path.resolve(process.argv[2]||'../../build/receipt');
const models=path.resolve(process.argv[3]||out);
process.chdir(__dirname);
fs.mkdirSync(out,{recursive:true});
const sha=data=>crypto.createHash('sha256').update(data).digest('hex');
const load=name=>fs.readFileSync(name);
const write=(name,data)=>fs.writeFileSync(path.join(out,name),data);
function model(name,hash){
 const data=load(path.join(models,name+'.tar'));
 if(sha(data)!==hash)throw Error('Unexpected model '+name);
 return data;
}
function bundle(options){
 return buildSync({platform:'browser',format:'iife',bundle:true,minify:true,write:false,
  legalComments:'none',target:'es2020',...options}).outputFiles[0].contents;
}
const cv=load('node_modules/@techstark/opencv-js/dist/opencv.js').toString();
write('opencv.cjs',require('./bindings.cjs')(cv));
const worker=bundle({entryPoints:['worker.js'],external:['fs','path'],
 define:{'import.meta.url':'self.location.href'},
 alias:{'@techstark/opencv-js':path.join(out,'opencv.cjs'),
 'onnxruntime-web':path.resolve('node_modules/onnxruntime-web/dist/ort.wasm.bundle.min.mjs')}});
const parts=[worker,load('node_modules/onnxruntime-web/dist/ort-wasm-simd-threaded.wasm'),
 model('PP-OCRv5_mobile_det','781056046c9ed77a15c94681605db6a0f62317c2e9cce6931c71da2478d4bc30'),
 model('korean_PP-OCRv5_mobile_rec','568ed8b43a260adc9f484d92105e425ea8cddf8ce16940c177bc12864cfb0eb0')];
const data=gzipSync(Buffer.concat(parts),{level:9,mtime:0});
const manifest={hash:sha(data),size:data.length,lengths:parts.map(p=>p.length)};
console.log(manifest);
write('pack.gz',data);
write('pack.json',JSON.stringify(manifest)+'\n');
const hash=bundle({stdin:{contents:"import {sha256} from '@noble/hashes/sha256'; export {sha256}",resolveDir:__dirname},globalName:'ReceiptHash'});
write('receipt-hash.js',Buffer.concat([Buffer.from('/* @noble/hashes 1.8.0\n'+load('node_modules/@noble/hashes/LICENSE')+'*/\n'),hash]));
