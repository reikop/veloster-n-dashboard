// Build the optional motion index buffer, sharing all vertices with the detailed model.
// npm install --prefix build/lod --ignore-scripts meshoptimizer@0.25.0
// node scripts/car3d_motion.mjs
// The resulting indices are an adaptation of the model credited in assets/car3d/LICENSE.txt.
import {readFileSync, writeFileSync} from 'node:fs';
import {crc32} from 'node:zlib'; // Node 22+
import {MeshoptSimplifier as simplify, MeshoptEncoder as encoder} from '../build/lod/node_modules/meshoptimizer/index.module.js';

await Promise.all([simplify.ready, encoder.ready]);
const root = new URL('../apps/dashboard/assets/car3d/', import.meta.url);
const mesh = readFileSync(new URL('veloster_n.bin', root));
if (mesh.toString('ascii',0,4)!=='VN3D' || mesh.readUInt32LE(4)!==3) throw Error('Unexpected mesh');
const count = mesh.readUInt32LE(8);
const words = (...a) => Buffer.from(Uint32Array.from(a).buffer);
const parts = [Buffer.from('VNL1'),words(crc32(mesh), count)];
let offset=12, full=0, moving=0;
for (let i=0;i<count;i++) {
    const program=mesh[offset], motion=mesh[offset+1];
    const vertices=mesh.readUInt32LE(offset+16), size=mesh.readUInt32LE(offset+20);
    offset+=24;
    const lock=new Uint8Array(vertices);
    const xyz=new Float32Array(vertices*3), attr=new Float32Array(vertices*6);
    for(let v=0;v<vertices;v++,offset+=28){
        for(let j=0;j<3;j++){
            xyz[v*3+j]=mesh.readFloatLE(offset+j*4);
            attr[v*6+j]=mesh.readInt16LE(offset+12+j*2)/32767;
            attr[v*6+3+j]=mesh[offset+20+j]/255;
        }
        if(program===0 && mesh.readUInt16LE(offset+18)===8)lock[v]=1;
        if(program===1){
            attr[v*6+3]=mesh.readUInt16LE(offset+24)/65535;
            attr[v*6+4]=mesh.readUInt16LE(offset+26)/65535;
            attr[v*6+5]=mesh.readUInt16LE(offset+18);
        }
    }
    const src=Uint32Array.from(new Uint16Array(mesh.buffer,mesh.byteOffset+offset,size));
    offset+=(size*2+3)&~3;
    full+=size;
    // Keep paint vertices locked. Preserve wheels, callipers, mirrors, glazing and plates. Each hinge and wheel stays independent.
    if(program>=2 || motion===1 || motion===2 || size<1200){ parts.push(words(0)); moving+=size; continue; }
    const ratio=program===1 ? .38 : .33;
    const weights=program===1 ? [.005,.005,.005,.07,.07,1] : [.008,.008,.008,.02,.02,.02];
    const [indices]=simplify.simplifyWithAttributes(src,xyz,3,attr,6,weights,lock,
        Math.floor(size*ratio/3)*3,.004,['Permissive','ErrorAbsolute']);
    if(!indices.length || indices.length>=size){ parts.push(words(0)); moving+=size; continue; }
    // Optimise post-transform cache order while preserving the original vertex addresses.
    const [remap,n]=encoder.reorderMesh(indices,true,false);
    const inverse=new Uint16Array(n);
    remap.forEach((to,from)=>{if(to<n)inverse[to]=from;});
    const result=Uint16Array.from(indices,k=>inverse[k]);
    parts.push(words(result.length),Buffer.from(result.buffer));
    moving+=result.length;
}
const data=Buffer.concat(parts);
writeFileSync(new URL('motion.idx',root),Buffer.concat([data,words(crc32(data))]));
console.log('Triangles', full/3, 'motion', moving/3, 'index bytes', data.length+4);
