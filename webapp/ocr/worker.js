// Runs in an isolated, single-use worker. Only packaged bytes are accepted.
import {PaddleOCR} from '@paddleocr/paddleocr-js';
import * as ort from 'onnxruntime-web';
let engine;
self.onmessage=async({data})=>{
 try{
  if(data.wasm){
   ort.env.wasm.wasmBinary=new Uint8Array(data.wasm);
   const files=new Map([['det',data.det],['rec',data.rec]]);
   engine=await PaddleOCR.create({
    textDetectionModelName:'PP-OCRv5_mobile_det',
    textRecognitionModelName:'korean_PP-OCRv5_mobile_rec',
    textDetectionModelAsset:{url:'det'},textRecognitionModelAsset:{url:'rec'},
    fetch:async key=>{
     if(!files.has(key))throw Error('Missing local model');
     return new Response(files.get(key));
    },
    ortOptions:{backend:'wasm',numThreads:1,proxy:false}
   });
   files.clear();
   self.postMessage({ready:true});
   return;
  }
  const mat=engine.cv.matFromImageData(data.image);
  try{
   const [page]=await engine.predict(mat,{textDetLimitType:'max',textDetLimitSideLen:data.limit});
   self.postMessage({items:page.items.map(({text,poly})=>({text,x:poly[0][0]}))});
  }finally{mat.delete()}
 }catch(error){
  self.postMessage({error:String(error.message||error).slice(0,240)});
 }
};
