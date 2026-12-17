// Static equivalents of the four code generators in the pinned OpenCV.js
// Emscripten bindings. Keep the page and worker free of JS eval permissions.
module.exports=function bindings(js){
 function replace(name,body){
  const from=js.indexOf('function '+name+'(');
  const end=js.indexOf('}function ',from);
  if(from<0||end<0||end-from>4500)throw Error('Review OpenCV binding '+name);
  js=js.slice(0,from)+body.toString()+js.slice(end+1);
 }
 replace('createNamedFunction',function createNamedFunction(name,body){
  return function(){return body.apply(this,arguments)};
 });
 replace('craftInvokerFunction',function craftInvokerFunction(name,types,owner,call,target){
  const start=owner!==null&&types[1]!==null?1:2;
  const stack=types.slice(1).some(t=>t&&t.destructorFunction===undefined);
  return function(...values){
   if(values.length!==types.length-2)throwBindingError(name+' argument count');
   const cleanup=stack?[]:null,args=[target];
   for(let i=start;i<types.length;i++){
    args.push(types[i].toWireType(cleanup,i===1?this:values[i-2]));
   }
   const result=call(...args);
   if(stack)runDestructors(cleanup);
   else for(let i=start;i<types.length;i++){
    if(types[i].destructorFunction)types[i].destructorFunction(args[i-start+1]);
   }
   if(types[0].name!=='void')return types[0].fromWireType(result);
  };
 });
 replace('__emval_get_method_caller',function __emval_get_method_caller(count,ptr){
  const [ret,...args]=__emval_lookupTypes(count,ptr);
  return __emval_addMethodCaller(function(handle,name,destructors,base){
   const values=args.map(type=>{
    const v=type.readValueFromPointer(base);
    base+=type.argPackAdvance;
    return v;
   });
   const result=handle[name](...values);
   args.forEach((t,i)=>{if(t.deleteObject)t.deleteObject(values[i])});
   if(!ret.isVoid)return ret.toWireType(destructors,result);
  });
 });
 js=js.replace(/function makeDynCaller\(dynCall\)\{.{1,1000}?\}var fp;/,
  'function makeDynCaller(dynCall){return (...args)=>dynCall(rawFunction,...args)}var fp;');
 if(/new Function\(|new_\(Function|\beval\(/.test(js))throw Error('Unexpected dynamic bindings');
 return js;
};
