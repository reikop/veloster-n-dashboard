// One photo, up to two bounded PNGs at different scales. No browser storage, URLs or network calls.
// At build time the loader, runtime and Korean LSTM are packed into this worker.
function bytes(base64){
 const s=atob(base64),out=new Uint8Array(s.length);
 for(let i=0;i<s.length;i++)out[i]=s.charCodeAt(i);
 return out;
}
let core,api;
self.onmessage=async({data})=>{
 try{
  if(!(data instanceof ArrayBuffer)||data.byteLength>12*1024*1024)throw Error();
  if(!core){
   self.postMessage({phase:'reading'});
   core=await TesseractCore({wasmBinary:bytes('__OCR_BINARY__'),print(){},printErr(){},TesseractProgress(){}});
   core.FS.writeFile('kor.traineddata',bytes('__OCR_KOREAN__'));
   api=new core.TessBaseAPI();
   if(api.Init(null,'kor',1)!==0)throw Error();
   api.SetVariable('tessedit_pageseg_mode','6');
   api.SetVariable('user_defined_dpi','300');
   api.SetVariable('preserve_interword_spaces','1');
  }
  core.FS.writeFile('/input',new Uint8Array(data));
  if(api.SetImageFile(1,0)!==0)throw Error();
  api.Recognize(null);
  const text=api.GetUTF8Text();
  api.Clear();
  self.postMessage({text:text.slice(0,12000)});
 }catch{self.postMessage({error:true});self.close()}
};
