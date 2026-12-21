async function local(path,body,controller=new AbortController(),tyres=true){
 const timer=setTimeout(()=>controller.abort(),path==='/sample'||path==='/circuit'?1500:path==='/navsearch'?8000:5000);
 const headers={'X-N-Code':token};
 if(path==='/sample'&&tyres)headers['X-N-Tyres']='1';
 if(body)headers['Content-Type']='text/plain;charset=UTF-8';
 try{
  const res=await fetch(path,{method:body?'POST':'GET',headers,body,signal:controller.signal,credentials:'omit',referrerPolicy:'same-origin',mode:'same-origin',redirect:'error',cache:'no-store'});
  if(res.status===403)return 'EXPIRED';
  if(res.status===429)return 'SLOW';
  if(!res.ok)return 'FAILED';
  return await res.text();
 }finally{clearTimeout(timer)}
}
function liveSocket(tyres=true){
 return new WebSocket((location.protocol==='https:'?'wss://':'ws://')+location.host+'/live',[tyres?'n-live-v2':'n-live-v1','session-'+token]);
}
