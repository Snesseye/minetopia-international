// Minetopia original cuboid models. X points toward the muzzle, Y up, Z across.
import fs from 'node:fs';
import {createRequire} from 'node:module';
const {PNG}=createRequire(import.meta.url)(process.env.PNGJS || 'pngjs');
function vehicleMaterial(bytes) {
  // Give solid panels a depth-writing surface. Preserve actual alpha holes
  // (cutouts), but avoid partially translucent paint behind glass.
  const texture=PNG.sync.read(bytes);
  for(let i=3;i<texture.data.length;i+=4) if(texture.data[i]>=245)texture.data[i]=255;
  return PNG.sync.write(texture);
}
import path from 'node:path';
import {deflateSync, crc32} from 'node:zlib';
import {fileURLToPath} from 'node:url';
process.chdir(path.dirname(fileURLToPath(import.meta.url)));
export function png(width,height,rgba) {
  function num(v){let n=Buffer.alloc(4);n.writeUInt32BE(v);return n}
  function section(tag,values){
    const body=Buffer.concat([Buffer.from(tag),values]);
    return Buffer.concat([num(values.length),body,num(crc32(body))])
  }
  const lines=Buffer.alloc((width*4+1)*height);
  for(let y=0;y<height;y++) lines.set(rgba.subarray(y*width*4,(y+1)*width*4),1+y*(width*4+1));
  return Buffer.concat([Buffer.from('89504e470d0a1a0a','hex'),
    section('IHDR',Buffer.concat([num(width),num(height),Buffer.from([8,6,0,0,0])])),
    section('IDAT',deflateSync(lines,{level:9})),section('IEND',Buffer.alloc(0))])
}
export const swatches={
  ink:'121318', carbon:'232428', graphite:'35363a', steel:'515257', edge:'777980', silver:'adbcc1', ivory:'f5e1bc', snow:'ecf5f2',
  shadow:'2f1e16', leather:'4e2e1a', saddle:'6a4025', cognac:'885233', stitch:'d39b66', bronze:'8b542f', brass:'d4963c', gold:'ffd97b',
  verdant:'184b4a',teal:'167779', mint:'4ddfc1', green:'498827',lime:'96d64a', leaf:'cefb76',orange:'ff783a',ruby:'c44632',
  copper:'bd5c30',glow:'ffab59', navy:'192c45',denim:'2c4668',blue:'4375a9',sky:'80c6e8',plum:'65396b',pink:'cc7291',
  race:'dc272c',forest:'386546',ocean:'146089',wine:'813254',berry:'b93e77'
};
const names=Object.keys(swatches);
export const atlas=Buffer.alloc(128*128*4);
let seed=3814;
for(let y=0;y<128;y++) for(let x=0;x<128;x++){
  const tile=(y>>4)*8+(x>>4), color=swatches[names[tile]]||'ffffff';
  seed=(Math.imul(seed,1664525)+1013904223)>>>0;
  let noise=(seed>>>28)-8;
  if(tile>=8&&tile<=12) noise+=((y%4==0)?-6:1);
  if(tile<6 && x%8===0)noise+=3;
  // Enamel highlights, woven fabric and brushed metal across the item palette.
  if(tile>=36)noise+=((y%16)<3?10:(y%16)>12?-9:0)+(x%8===0?4:0);
  if(tile===39 || tile===40 || tile===9)noise+=(x+y)%3===0?6:-3;
  if(tile>=3 && tile<=5)noise+=y%4===0?6:-2;
  const i=(128*y+x)*4;
  for(let k=0;k<3;k++)atlas[i+k]=Math.min(255,Math.max(0,parseInt(color.slice(2*k,2*k+2),16)+noise));
  atlas[i+3]=255;
}
const images=png(128,128,atlas);
export const models={};
let parts=[];
function box(c,x,y,z,w,h,d,angle=0,ox=x+w/2,oy=y+h/2){
  let j=names.indexOf(c); if(j<0) throw Error(c);
  let u=(j%8)*2,v=Math.floor(j/8)*2;
  const faces={};
  for(let f of ['north','south','east','west','up','down']) faces[f]={uv:[u+.125,v+.125,u+1.875,v+1.875],texture:'#skin'};
  const b={from:[x,y,z],to:[x+w,y+h,z+d],faces};
  if(angle) b.rotation={origin:[ox,oy,8],axis:'z',angle};
  parts.push(b);
}
function core(c,x,y,w,h,d,...rot){box(c,x,y,8-d/2,w,h,d,...rot)}
function sides(c,x,y,w,h,span,thick=.16,...rot){
  for(const z of [8-span/2-thick,8+span/2])box(c,x,y,z,w,h,thick,...rot);
}
function display(rotation,translation,scale){return {rotation,translation,scale:[scale,scale,scale]}}
function finish(id,scale=1,hold=.75,offset=0){
  const gun=id==='carbine'||id==='pistol';
  const displayModes={
    gui:display(id==='pistol'?[10,-12,-5]:id==='carbine'?[8,-13,22]:id==='suitcase'?[21,-35,0]:id==='pass'?[10,-15,12]:[24,-30,0],[0,offset,0],scale),
    ground:display([0,0,0],[0,3,0],id==='bullet'?.52:.47),
    fixed:display([0,180,0],[0,0,0],scale),
    head:display([0,0,0],[0,12,0],.6)
  };
  for(let hand of ['righthand','lefthand']){
    const s=hand==='righthand'?1:-1;
    displayModes['firstperson_'+hand]=gun?display([0,(id==='pistol'?90:96)*s,id==='pistol'?0:-3],id==='pistol'?[-1,3.8,-1.7]:[-.9,3,-4.8],hold)
       :display([0,24*s,0],[1,1,-1],hold);
    displayModes['thirdperson_'+hand]=gun?display([id==='pistol'?70:67,90*s,0],id==='pistol'?[0,3.8,2]:[0,4.5,3],hold*.89)
       :id==='suitcase'?display([71,90*s,0],[.5,-3.6,-2.1],.63):display([0,70*s,0],[0,2,1],hold);
  }
  if(gun) {
    // Smaller grip depth and a shallower receiver give the slim side-on silhouettes of the references.
    const zScale = id==='pistol'?.79:.81;
    const yScale = id==='pistol'?.93:.88;
    for(const element of parts) {
      for (const point of [element.from,element.to,element.rotation?.origin])if (point) {
        point[2]=8+(point[2]-8)*zScale;
        point[1]=8+(point[1]-8)*yScale;
      }
    }
  }
  models[id]={gui_light:'side',textures:{particle:'minetopia:item/palette',skin:'minetopia:item/palette'},display:displayModes,elements:parts};
  parts=[];
}
// Compact sidearm. Layered slide, recessed grip and contrasting sight.
core('ink',2.45,8.35,11.3,1.3,2.38);
core('graphite',1.8,9.52,12.4,2.32,2.74);
core('steel',2.1,11.8,11.8,.34,2.26);
core('carbon',14.15,10.05,.48,1.44,1.6);
core('ink',14.6,10.28,.08,1.02,1.08);
core('ink',2.2,12.1,1,.54,1.68);
core('orange',13.05,12.1,.56,.45,.58);
core('ink',4.1,2.18,3.2,6.55,2.52,-22.5,5.7,8.6);
core('carbon',3.74,1.66,3.82,.8,2.94,-22.5,5.7,8.6);
sides('graphite',4.35,2.65,2.68,5.08,2.5,.18,-22.5,5.7,8.6);
for(let i=0;i<5;i++)sides('carbon',4.6,3+i*.86,2.07,.26,2.84,.12,-22.5,5.7,8.6);
sides('mint',5.04,6.5,1.15,.42,3.08,.06,-22.5,5.7,8.6);
for(let i=0;i<4;i++) sides('ink',2.51+i*.65,9.85,.29,1.61,2.74,.08,-22.5);
sides('edge',6.3,11.06,4.35,.27,2.74,.07);
sides('carbon',11.38,9.79,2.3,.35,2.74,.08);
core('carbon',6,6.08,4.12,.46,1.15);
core('carbon',9.65,6.48,.46,2,1.15);
core('steel',7.72,7.12,.5,1.39,.82,-22.5);
core('graphite',10.27,8.02,3.5,.37,1.92);
// Stepped slide, countersunk side details and a textured grip.
for(let i=0;i<5;i++){
  core(i===4?'steel':'graphite',2.03,11.67+i*.11,11.89,.12,2.7-i*.23);
  core('carbon',1.66+.055*i,10+i*.36,.35,.37,2.52-i*.08);
}
for (let i=0;i<12;i++) {
  for(let j=0;j<7;j++) sides((i+j)%2?'graphite':'steel',4.75+j*.265,2.94+i*.277,.135,.117,3.07,.043,-22.5,5.7,8.6);
}
sides('ink',7.72,10.03,3.42,1.31,2.91,.05);
sides('steel',7.95,10.17,2.93,1.02,3.01,.04);
sides('edge',7.95,10.99,2.93,.19,3.09,.025);
sides('graphite',10.07,8.57,3.58,.39,2.38,.05);
for(let i=0;i<6;i++)sides('ink',11.5+i*.35,10.01,.14,1.23,2.76,.05,-22.5);
for(let [x,y] of [[4.5,8.77],[6.68,8.87],[8.95,8.83]]){
  sides('graphite',x,y,.39,.39,2.4,.1);
  sides('silver',x+.11,y+.11,.17,.17,2.6,.035);
}
for(let i=0;i<4;i++) core('carbon',9.32+i*.12,6.19+i*.12,.43,.53,1.12);
for(let i=0;i<4;i++) core('carbon',7.21+i*.13,6.94+i*.14,.45,.2,.77);
sides('steel',4.55,9.33,2.13,.37,2.91,.08);
sides('ink',4.79,9.39,1.68,.22,3.07,.04);
core('steel',1.66,11.87,1.76,.47,1.72);
core('ink',1.68,12.33,1.19,.24,1.18);
finish('pistol',1.03,.8,.55);
// City carbine with a stepped stock, amber fore-end and raised optic.
core('carbon',-5.3,8.6,7.4,2,2.65);
core('graphite',-5.4,6.48,2.2,4.58,2.84);
core('ink',-6,6.05,.84,5.43,3.1);
core('steel',-3.6,7.51,3.38,1.4,2.4,22.5);
sides('steel',-4.9,9.13,3.74,.43,2.66);
core('ink',.35,8.12,9.42,3.35,3.14);
core('graphite',.04,10.4,10.47,1.55,3.28);
core('steel',1.05,12,13.07,.36,2.3);
for(let i=0;i<12;i++) core('carbon',1.05+i*1.1,12.35,.68,.39,2.35);
core('ink',4,12.65,4.76,.53,2.42);
core('graphite',4.62,13.18,3.08,1.68,2.04);
core('carbon',4.1,12.91,.68,2.24,2.52);
core('carbon',7.6,12.91,.68,2.24,2.52);
core('mint',8.28,13.27,.1,1.46,1.74);
core('carbon',2.4,3.39,2.42,5.15,2.4,-22.5,3.6,8.45);
sides('steel',2.72,3.9,1.8,3.51,2.4,.15,-22.5,3.6,8.45);
core('ink',2.2,2.94,2.83,.56,2.77,-22.5,3.6,8.45);
core('ink',3.5,6.25,3.8,.44,1);
core('steel',5.25,6.99,.5,1.4,.8,-22.5);
core('graphite',6.55,2.04,3.04,6.52,2.54,22.5,8,8.43);
for(let i=0;i<3;i++) sides('carbon',6.94+i*.79,2.41,.4,4.94,2.54,.12,22.5,8,8.43);
core('ink',6.27,1.59,3.52,.79,2.95,22.5,8,8.43);
core('graphite',9.5,8.25,6.11,3.6,3.02);
core('carbon',9.77,8.22,5.58,1.85,3.36);
for(let i=0;i<5;i++) sides('ink',10+i*1.05,10.42,.61,.89,3.02,.16);
core('carbon',15.48,8.7,.72,3.1,3.45);
core('steel',16.2,9.48,4.6,1.27,1.53);
core('ink',20.17,9.05,2.01,2.05,2.26);
for(let i=0;i<2;i++) sides('graphite',20.43+.75*i,9.43,.34,1.34,2.26,.11);
core('carbon',17.24,10.55,.88,2.1,1.25);
core('orange',17.42,12.58,.5,.5,.5);
sides('steel',1.37,9.21,4.93,.48,3.14);
sides('bronze',7.12,9.04,1.65,.71,3.14);
sides('silver',3.75,10.78,4.05,.42,3.28);
// Chassis ribbing, inset bolt, rimmed muzzle and beveled optic.
for(let i=0;i<12;i++){
  sides('graphite',9.79+i*.46,8.4,.25,1.55,3.36,.09);
  core('graphite',10+i*.45,7.99,.29,.26,2.1);
  core('graphite',-6.1,6.3+i*.4,.26,.23,3.13);
}
for(let i=0;i<8;i++){
  sides('ink',2.95,4.23+i*.36,1.39,.14,2.7,.05,-22.5,3.6,8.45);
  core('carbon',16.28+i*.45,9.33,.16,1.58,1.68);
}
for(let i=0;i<6;i++){
  core('graphite',-5.2+i*.49,6.43+i*.34,.57,1.92-i*.13,2.47);
  sides('graphite',6.73,2.3+i*.86,2.64,.15,2.78,.05,22.5,8,8.43);
}
for(let i=0;i<4;i++){
  core('carbon',4.19,14.61+i*.25,4.03,.26,2.51-.47*i);
  core('ink',20.07,10.79+i*.16,2.1,.17,2.23-.44*i);
  core('ink',20.07,9.31-i*.16,2.1,.17,2.23-.44*i);
  sides('steel',-.12+i*.26,10.2-i*.13,.47,.45,3.31,.1);
}
core('ink',16.71,9.22,.71,1.79,1.84);
core('ink',19.32,9.22,.39,1.79,1.84);
core('steel',22.08,9.28,.19,1.69,1.68);
core('ink',22.26,9.45,.07,1.36,1.37);
sides('ink',2.08,10.62,5.61,.91,3.31,.1);
sides('steel',2.18,10.78,4.15,.42,3.51,.1);
sides('edge',5.93,10.68,.58,.64,3.71,.22);
sides('ink',1.14,8.63,1.75,1.12,3.14,.11);
for(let [x,y] of [[1.63,8.88],[3.77,8.74],[6.42,9.47],[8.98,9.04],[14.93,10.59],[-4.53,7.38]]){
  sides('ink',x,y,.47,.47,3.4,.07);
  sides('edge',x+.09,y+.09,.29,.29,3.54,.06);
  sides('graphite',x+.16,y+.16,.15,.15,3.66,.08);
}
finish('carbine',.54,.75,-.24);
// Brass cartridge and the separate flying round.
for(let [x,z] of [[5,8.7],[10,7.3]]){
  box('bronze',x-1.95,1.55,z-1.95,3.9,.76,3.9);
  box('brass',x-1.63,2.3,z-1.63,3.26,.58,3.26);
  box('gold',x-1.87,2.85,z-1.87,3.74,6.65,3.74);
  box('brass',x-1.56,9.49,z-1.56,3.12,.82,3.12);
  box('copper',x-1.37,10.3,z-1.37,2.74,2.42,2.74);
  box('glow',x-.92,12.7,z-.92,1.84,1.13,1.84);
  box('copper',x-.46,13.8,z-.46,.92,.72,.92);
  box('ivory',x-.95,3.25,z+1.87,.45,5.56,.08);
}
// Micro-stepped brass edges.
for(const [x,z] of [[5,8.7],[10,7.3]]) {
  for (const [y,w,h,c] of [[1.54,3.91,.75,'bronze'],[2.86,3.75,6.61,'brass'],[9.51,3.14,.79,'bronze'],[10.32,2.75,2.37,'copper'],[12.71,1.85,1.11,'glow']]) {
    for(let i=1;i<=4;i++) {
      let a=w*(1+i*.047),b=w*(1-i*.14);
      box(c,x-a/2,y,z-b/2,a,h,b);
      box(c,x-b/2,y,z-a/2,b,h,a);
    }
  }
}
finish('ammo',.95,.49);
core('bronze',3,6,1.52,4,4);
core('copper',4.5,5.81,5.16,4.38,4.38);
core('gold',5.24,5.72,.92,4.56,4.56);
core('glow',9.65,6.34,1.86,3.32,3.32);
core('brass',11.48,6.95,1.64,2.1,2.1);
finish('bullet',1,.6);
// Hand luggage with stitched leather panels, brass feet, clasps, a handle and a tag.
core('shadow',.65,1.55,14.7,10.69,5.78);
core('saddle',.34,1.95,15.32,9.86,5.38);
core('leather',.45,1.57,15.1,10.66,.47);
sides('saddle',1.05,2,13.9,9.8,5.78,.13);
sides('cognac',1.48,2.55,13.04,8.74,6.04,.09);
for(let x of [3.15,11.51]){
  core('shadow',x,1.34,1.37,11.17,6.53);
  sides('leather',x+.19,1.64,.99,10.63,6.53,.1);
  sides('brass',x-.18,8.05,1.74,1.92,6.73,.14);
  sides('shadow',x+.14,8.36,1.1,1.31,7.01,.07);
  sides('gold',x+.55,8.36,.3,1.18,7.15,.06);
  core('bronze',x,.91,1.39,.5,4.2);
}
for(let x of [.55,13.92]) for(let y of [1.71,10.51]){
  sides('bronze',x,y,1.52,1.6,5.99,.22);
  sides('gold',x+.5,y+.51,.45,.47,6.43,.08);
}
for(let i=0;i<6;i++) for(let y of [2.78,10.86]) sides('stitch',4.95+i*1.08,y,.61,.13,6.22,.04);
core('shadow',5.17,12.52,.9,1.86,1.2);
core('shadow',9.93,12.52,.9,1.86,1.2);
core('leather',5.19,14.19,5.61,.91,1.34);
for(let x of [4.96,9.69]) core('brass',x,12.2,1.34,.71,1.63);
sides('bronze',6.62,6.21,2.76,1.68,6.22,.1);
sides('gold',6.9,6.52,2.2,1.06,6.42,.06);
sides('shadow',7.8,6.55,.4,.65,6.54,.05);
box('ivory',9.34,7.24,11.16,1.54,2.62,.21,22.5);
box('denim',9.57,7.83,11.38,1.1,.61,.04,22.5,10.11,8.55);
// Welt seams, reinforced corners and small rivets.
for(let x of [1.32,14.47,3.33,4.14,11.7,12.55]) for(let i=0;i<10;i++)
  sides('stitch',x,3.38+i*.74,.105,.27,(x<2||x>14)?6.08:6.74,.043);
for(let x of [1.1,14.25])for(let y of [2.26,10.74]) {
  sides('leather',x-.21,y-.18,1.01,1.06,6.45,.07);
  sides('brass',x+.01,y+.03,.57,.57,6.59,.05);
  sides('gold',x+.09,y+.17,.22,.21,6.69,.06);
}
for(let i=0;i<4;i++){
  core('shadow',5.1+i*.17,13.74+i*.16,.98,.44,1.27);
  core('shadow',9.97-i*.17,13.74+i*.16,.98,.44,1.27);
}
for(let y of [2.37,10.98])core('leather',.26,y,15.48,.21,5.64);
finish('suitcase',.84,.69);
// Slim bank card.
core('green',.56,3.28,14.88,9.44,.68);
sides('lime',.87,3.58,14.26,8.84,.68,.05);
box('leaf',1,10.44,8.51,13.92,1.78,.05);
box('gold',2.05,7.37,8.52,3.07,2.1,.09);
box('bronze',3.48,7.4,8.62,.2,2,.03);
box('bronze',2.15,8.29,8.62,2.87,.21,.03);
for(let i=0;i<4;i++) box('verdant',2+i*3.13,5.44,8.49,2.34,.65,.1);
box('ink',.93,9.65,7.48,14.14,1.77,.12);
box('ivory',10.55,7.82,8.48,1.63,1.63,.13,45);
box('verdant',12.22,7.82,8.48,1.63,1.63,.13,45);
// A small city skyline and a signature strip.
for(let i=0;i<14;i++){
  let h=[.6,1.24,2.04,1.46,2.5,2.89,1.48,1.7,.79,1.3,1.78,2.35,.91,.64][i];
  box(i%2?'green':'verdant',1.04+i*.99,3.62,8.51,.97,h*.57,.08);
  if(h>1.3)box('leaf',1.28+i*.99,3.99,8.6,.17,.21,.03);
}
box('ivory',2.11,7.93,7.47,9.18,1.22,.08);
for(let i=0;i<5;i++) box('green',2.21+i*.56,11.05,8.61,.22,.59,.08);
finish('pass',.97,.45);
core('navy',7,1,2,12.3,2);
for(let y of [1,3.3,5.6,7.9,10.2,12.5]) core('brass',6.75,y,2.5,.52,2.5);
core('teal',5.89,11.04,4.22,4.22,3.06,45);
sides('mint',6.61,11.76,2.78,2.78,3.06,.17,45);
sides('ivory',7.43,12.58,1.14,1.14,3.4,.08,45);
finish('wand',.92,.8);
core('navy',1.25,3.05,13.5,8.1,6.5);
core('blue',1.05,8.27,13.9,3.14,6.88);
core('carbon',1.01,7.69,13.98,.65,6.98);
for(let x of [3.21,11.41]) sides('silver',x,7.03,1.38,2.02,6.98,.15);
core('graphite',5.4,11.36,1.03,1.64,1.25);
core('graphite',9.57,11.36,1.03,1.64,1.25);
core('steel',5.42,12.96,5.17,.9,1.36);
sides('orange',7.49,4.28,1.02,2.49,6.5,.2,45);
sides('orange',7.49,4.28,1.02,2.49,6.5,.2,-45);
finish('kit',.91,.7);
// Portable gasoline can with a recessed handle, steel safety cap and pressed ribs.
core('shadow',2.52,1.15,10.96,.68,6.45);
core('ruby',2.66,1.8,10.68,9.82,6.14);
core('ruby',3.89,11.51,9.4,.85,5.91);
core('ruby',5.96,12.28,1.24,2.1,2.23);
core('ruby',11.92,12.28,1.24,2.1,2.23);
core('carbon',5.98,14.18,7.18,.88,2.37);
core('graphite',2.5,11.65,2.7,.92,3.54,22.5);
core('brass',2.23,12.35,2.79,1.14,3.69,22.5);
for(let a of [-45,45])sides('copper',7.54,2.37,.91,8.52,6.14,.23,a);
sides('ivory',6.21,5.07,3.58,3.13,6.61,.12);
sides('carbon',7.39,5.72,1.22,1.38,6.86,.13,45);
finish('gasoline',.9,.63);
for (let id of ['mustang','corvette','ram','compact','v8','transmission','brakes','injection','tank','spoiler',
                'mustang_sport','corvette_sport','ram_sport','compact_sport']) {
  models[id]=JSON.parse(fs.readFileSync('garage/'+id+'.json','utf8'));
}
// The seat is on the centreline. Move the entire steering assembly, including
// pivot points, as one rigid group and leave a clear view over the dash.
const cockpits = {
  mustang:[[20,21,22], 21, .87, .57, 2.94],
  ram:[[25,26,27], 26, 1.01, .69, 2.4],
  compact:[[36,37,77,78], 37, .88, .52, 2.4],
  corvette:[[8,9], 9, .88, .48, 2.72]
};
for(const [car,[indices,rim,h,reach,sy]] of Object.entries(cockpits)) for(const suffix of ['','_sport']) {
  const m=models[car+suffix], r=m.elements[rim];
  const center=r.from.map((v,i)=>(v+r.to[i])/2);
  if(r.rotation) {
    const [,y,z]=r.rotation.origin, a=r.rotation.angle*Math.PI/180;
    const dy=center[1]-y,dz=center[2]-z;
    center[1]=y+dy*Math.cos(a)-dz*Math.sin(a);
    center[2]=z+dy*Math.sin(a)+dz*Math.cos(a);
  }
  const shift=[8,8+16*h/sy,8-16*reach/2.4].map((v,i)=>v-center[i]);
  for(const i of indices){
    const e=m.elements[i];
    for(const point of [e.from,e.to,e.rotation?.origin].filter(Boolean))
      for(let j=0;j<3;j++)point[j]+=shift[j];
  }
  for(const e of m.elements)for(const [direction,face] of Object.entries(e.faces)){
    delete face.tintindex;
    const axis=['west','east'].includes(direction)?0:['up','down'].includes(direction)?1:2;
    if(e.from.some((p,i)=>i!==axis && p===e.to[i])) {delete e.faces[direction];continue;}
    for(let i=0;i<2;i++)if(face.uv[i]===face.uv[i+2])face.uv[i+2]+=face.uv[i]<16?.001:-.001;
  }
  // Give the Ram's spoiler the same material pass as its body.
  if(car==='ram')m.textures.bar='minetopia:item/garage/trim';
}
import {city} from './city.mjs';
import {sounds} from './engine.mjs';
const extras=city(models,png,fs);
// A hinged pair of brushed steel cuffs with a short chain, lock barrels and pins.
for(const sign of [-1,1]){
 const cx=8+sign*4.34,cy=7.92;
 for(let i=0;i<8;i++){
   const angle=i*45,rad=angle*Math.PI/180, norm=angle%90, rot=norm>45?norm-90:norm;
   const x=cx+Math.cos(rad)*2.68,y=cy+Math.sin(rad)*2.68;
   const vertical=angle%180<90, w=vertical?.91:2.5,h=vertical?2.5:.91;
   core(i<4?'silver':'edge',x-w/2,y-h/2,w,h,.86,rot);
   box('steel',x-w*.46,y-h*.46,8.43,w*.92,h*.92,.12,rot);
   box('silver',x-w*.41,y-h*.41,8.55,w*.82,h*.82,.055,rot);
 }
 const edge=cx-sign*2.7;
 core('graphite',edge-.7,6.65,1.4,2.54,1.32);
 sides('edge',edge-.67,6.78,1.34,2.28,1.32,.1);
 sides('silver',edge-.58,6.94,1.16,1.94,1.52,.07);
 sides('ink',edge-.245,8.02,.49,.5,1.66,.08);
 sides('ink',edge-.135,7.46,.27,.68,1.66,.09);
 core('steel',cx+sign*2.65-.55,7.31,1.1,1.23,1.12);
 sides('silver',cx+sign*2.65-.29,7.65,.58,.58,1.12,.08,45);
}
for(let i=0;i<3;i++){
 const x=7.13+i*.83,y=i===1?7.04:7.45;
 if(i===1){
   for(let z of [7.6,8.27])box('silver',x-.61,y,z,1.22,.33,.2);
   for(let t of [-.61,.39])box('steel',x+t,y,7.6,.22,.33,.85);
 }else{
   for(let dy of [-.35,.35])core('silver',x-.53,y+dy,1.06,.22,.31);
   for(let t of [-.57,.35])core('edge',x+t,y-.25,.22,.6,.35);
 }
}
finish('cuffs',.97,.45);
const poses={
 // Rotation, translation in model pixels and scale for a resting first-person view.
 pass:[[-6,-8,-10],[-.72,3.65,-2.8],.33],
 suitcase:[[8,29,1],[-1.28,3.8,-3.9],.35],
 kit:[[14,36,-4],[-1.95,3.6,-2.9],.39],
 gasoline:[[12,-31,1],[-1.25,3.78,-3.7],.36],
 ammo:[[9,22,-12],[-2,3.6,-2.8],.38],
 wand:[[1,21,-24],[-1.7,3.4,-3.2],.54],
 cuffs:[[7,6,-13],[-1.7,2.95,-2.2],.445],
 pistol:[[0,97,-2],[-1.82,4.47,-3.86],.6],
 carbine:[[0,99,-2],[-2.23,4.05,-6.5],.54]
};
const pipes={mustang:[4.48,.56,.235,2.94],ram:[4.85,.82,.35,2.4],corvette:[4.36,.35,.21,2.72],compact:[3.46,.48,.235,2.4]};
for(const id of Object.keys(models)) {
 const m=models[id], key=id.replace('_sport','');
 const car=pipes[key], tool=['v8','transmission','brakes','tank','injection','spoiler'].includes(id);
 if(!car && !tool && !(id in poses))continue;
 if(car){
   const [length,gap,y,sy]=car;
   m.textures.trim='minetopia:item/garage/trim';
   // City registration plates are fixed to the bumper, clear of the wheel pivots.
   const [fy,ry,rz]={
     mustang:[10.86,10.48,22.94],ram:[11.48,11.58,24.19],
     corvette:[10.49,10.92,21.14],compact:[9.76,10.41,19.54]
   }[key];
   for(const sign of [-1,1]){
     const z=sign<0?8-length/.30:rz,y=sign<0?fy:ry;
     function plate(c,x,dy,w,h,t){
       box(c,8+x,y+dy,sign<0?z-t:z-.18,w,h,t+.18);
       const e=parts.pop();
       for(const f of Object.values(e.faces))f.texture='#trim';
       m.elements.push(e);
     }
     plate('carbon',-1.82,-.56,3.64,1.12,.09);
     plate('gold',-1.73,-.47,3.46,.94,.13);
     plate('ocean',sign<0?1.39:-1.73,-.47,.34,.94,.16);
     for(const x of [-1.12,-.78,-.24,.1,.63,.97])plate('ink',x,-.24,.2,.48,.175);
   }
   for(const side of key==='compact'?[1]:[-1,1]){
     const cx=8+side*gap*16/2.4,cy=8+y*16/sy,cz=8+(length/2+.033)*16/2.4;
     const pipe=(w,h,back,front,color)=>{
       const uv=[color*2+.18,.18,color*2+1.82,1.82],faces={};
       for(const face of ['north','east','south','west','up','down'])faces[face]={uv,texture:'#trim'};
       m.elements.push({from:[cx-w,cy-h,cz+back],to:[cx+w,cy+h,cz+front],faces});
     };
     pipe(.48,.47,-2.7,0,3);pipe(.54,.51,-.25,.04,5);pipe(.415,.39,.04,.055,0);
   }
 }
 // Minecraft mirrors left-hand rotations/translations automatically.
 for(const side of ['righthand','lefthand']){
    const pose=car?[[2,33,1],[-1.05,2.5,-3.25],.184*4.48/car[0]]:
       tool?[[16,35,-6],[-2,3.56,-3.1],.42]:poses[id];
    m.display['firstperson_'+side]=display(...pose);
    let third=car?[[74,55,0],[0,1.15,.85],.17*4.48/car[0]]:
       tool?[[62,27,0],[0,1,1],.4]:({
        suitcase:[[78,90,0],[0,-3.65,-1.9],.58],
        gasoline:[[75,90,0],[0,-2.7,-1.6],.52],
        pass:[[20,10,0],[0,1,0],.31],
        cuffs:[[76,15,0],[0,.5,.5],.415],
        pistol:[[70,90,0],[0,3.1,1.9],.64],
        carbine:[[67,90,0],[0,4.35,3.1],.62],
        wand:[[74,0,0],[0,2.2,.7],.57]
       }[id]||[[55,20,0],[0,1.5,.5],.42]);
    m.display['thirdperson_'+side]=display(...third);
    if(side==='lefthand' && ['pistol','carbine'].includes(id)){
      // The muzzle points down local X, so undo the hand's automatic yaw inversion.
      for(const context of ['firstperson_','thirdperson_']) {
         const t=m.display[context+side];
         t.rotation=[t.rotation[0],t.rotation[1]-180,-t.rotation[2]];
      }
    }
 }
}
// The item in your hand retains all four wheels. In the world, each axle has
// its own local X pivot. Pivots in road units match Motor.Model in the plugin.
export const axles={
 mustang: [1.540,1.259,.3049,i=>i>=34 && i<70],
 corvette:[1.404,1.185,.365, i=>i>=41 && i<81],
 ram:     [1.671,1.455,.3903,i=>i>=33 && i<73 && i%10!==2], // fixed fenders
 compact: [1.027,1.247,.3184,i=>i>=88 && i<132] // omit duplicate wheel set
};
for(const [car,[front,rear,radius,moving]] of Object.entries(axles)){
  const base=models[car];
  for(const suffix of ['','_sport']){
    const m=models[car+suffix];
    const elements=m.elements.filter((e,i)=>!moving(i) && !(car==='compact' && i>=132 && i<182));
    models['drive_'+car+suffix]={...m,elements};
  }
  for(const [name,z] of [['front',-front],['rear',rear]]){
    const elements=[];
    for(const [i,e] of base.elements.entries()){
      if(!moving(i))continue;
      let y=(e.from[1]+e.to[1])/2,depth=(e.from[2]+e.to[2])/2;
      if(e.rotation?.axis==='x'){
        const [,cy,cz]=e.rotation.origin,a=e.rotation.angle*Math.PI/180;
        depth=cz+(depth-cz)*Math.cos(a)+(y-cy)*Math.sin(a);
      }
      if((depth-8)*z<=0)continue;
      const wheel=structuredClone(e);
      for(const point of [wheel.from,wheel.to,wheel.rotation?.origin].filter(Boolean)){
        point[1]-=radius/.15;
        point[2]-=z/.15;
      }
      elements.push(wheel);
    }
    models['axle_'+car+'_'+name]={...base,elements};
  }
}
// Sentinel. Local north (-Z) becomes the front of the mounted device.
const leds=Buffer.alloc(16*32*4);
for(let i=0;i<512;i++)leds.set(i<256?[255,67,47,255]:[92,16,24,255],i*4);
extras['assets/minetopia/textures/item/signal.png']=png(16,32,leds);
extras['assets/minetopia/textures/item/signal.png.mcmeta']={animation:{frames:[0,1],frametime:9,interpolate:true}};
function lamp(x,y,z,w,h,d){
  box('ruby',x,y,z,w,h,d);
  for(const f of Object.values(parts.at(-1).faces)){f.texture='#signal';f.uv=[1,1,7,7];}
}
function device(id,scale,hold,yaw){
  finish(id,scale,hold);
  const model=models[id];
  if(id==='camera')model.textures.signal='minetopia:item/signal';
  model.display.gui=display([22,yaw,0],[0,id==='computer'?1:0,0],scale);
  for(const hand of ['lefthand','righthand']){
    model.display['firstperson_'+hand]=display([14,145,3],[-1.42,3.04,-3.6],hold);
    model.display['thirdperson_'+hand]=display([65,155,0],[0,1,0],hold*.9);
  }
}
// Weather hood, graphite body, IR emitters, layered optical glass and rear vents.
box('graphite',4.6,4.92,2.7,6.8,6.1,10.8);
box('silver',4.36,5.25,3,7.28,5.87,9.72);
box('snow',3.97,11.06,.15,8.06,.55,13.2);
box('silver',4.03,10.15,.16,.48,.96,13.08);
box('silver',11.49,10.15,.16,.48,.96,13.08);
box('steel',4.52,4.79,4.1,6.96,.5,8.84);
box('carbon',4.51,5.16,2.14,6.98,5.71,1.05);
box('ink',4.75,5.36,2.06,6.5,5.27,.1);
for(const [r,z,c] of [[2.34,1.87,'steel'],[2.12,1.66,'ink'],[1.74,1.55,'navy'],[1.41,1.42,'teal'],[1.1,1.3,'navy'],[.76,1.22,'ink']]){
  for(let angle of [-45,0,45])box(c,8-r,8-.415*r,z,2*r,.83*r,.22,angle,8,8);
  box(c,8-.415*r,8-r,z,.83*r,2*r,.22);

}
box('sky',7.08,8.55,1.18,.7,.47,.12);
box('snow',7.62,8.43,1.14,.28,.28,.11);
for(let x of [5.2,10.42])for(let i=0;i<4;i++)box('edge',x,6.45+i*.89,1.93,.36,.36,.15);
lamp(10.13,9.86,1.91,.73,.38,.16);
for(let x of [4.27,11.625]){
  box('graphite',x,6.63,6.8,.11,1.78,4.82);
  box('teal',x-.025,7.9,6.85,.16,.25,4.72);
  for(let i=0;i<5;i++)box('ink',x-.03,6.85,7+i*.89,.17,.77,.39);
}
box('carbon',5,5.6,13.45,6,4.82,.38);
for(let i=0;i<4;i++)box('edge',5.5,6.1+i*.89,13.8,5,.24,.14);
device('camera',1.06,.46,143);
// The map in the fixed frame sits just in front of this recessed screen.
box('carbon',-.78,-.84,14.68,17.56,17.62,1.32);
box('navy',0,0,14.61,16,16,.22);
for(let x of [-.95,16])box('graphite',x,-.96,14.14,.95,17.92,1.79);
box('steel',-.96,16,14.1,17.92,.96,1.85);
box('ink',-.97,-1,14.02,17.94,1,1.91);
for(let j of [0,1,2])box(j===0?'mint':'teal',14.8-j*.65,-.61,13.95,.42,.25,.12);
box('edge',6.9,-.64,13.95,2.2,.26,.12);
box('ink',-.6,-2.14,4.8,17.2,.62,11.2);
box('steel',-.49,-1.56,4.9,16.98,.25,10.9);
box('graphite',.25,-1.29,5.6,12.68,.22,6.34);
for(let row=0;row<5;row++)for(let k=0;k<11;k++){
  if(row===0 && k>2 && k<7)continue;
  box(row===4 && k===0?'ruby':k===10 && row===1?'mint':row===4?'steel':'carbon',
     .48+k*1.12,-1.08,5.86+row*1.2,row===0&&k===2?5.43:.94,.37,.98);
}
box('navy',13.28,-1.28,5.61,2.87,.11,6.32);
box('carbon',13.64,-1.17,7.06,2.12,.57,3.55);
box('edge',14.51,-.61,9.14,.34,.12,.87);
for(let i=0;i<5;i++)box('teal',.92,13.82-i*.86,14.55,[6,3,8,7,4][i],.31,.08);
device('computer',.60,.268,156);
// The fixed base stays against the wall while the camera head pans and tilts.
box('steel',4.65,1.1,14.95,6.7,6.8,1.05);
box('graphite',5.12,1.56,14.46,5.76,5.88,.5);
for(let x of [5.39,10])for(let y of [1.94,6.46])box('silver',x,y,14.33,.55,.55,.17);
box('carbon',6.76,2.2,6.9,2.48,1.85,7.63);
box('silver',6.57,3.7,6.57,2.86,1.2,2.86);
box('steel',7.13,4.86,7.13,1.74,3.23,1.74);
device('camera_base',.76,.39,145);
// Night Bite • 16 x 32 x 16 street cabinet with a moving LED chase.
const chase=Buffer.alloc(16*16*8*4);
for(let f=0;f<8;f++)for(let y=0;y<16;y++)for(let x=0;x<16;x++){
 const lit=((x+16-f*2)%16)<4;
 chase.set(lit?[255,251,198,255]:[248,96,39,255],4*((16*f+y)*16+x));
}
extras['assets/minetopia/textures/item/chase.png']=png(16,128,chase);
extras['assets/minetopia/textures/item/chase.png.mcmeta']={animation:{frametime:2}};
function strip(x,y,z,w,h){
 box('orange',x,y,z,w,h,.14);
 for(const face of Object.values(parts.at(-1).faces)){face.texture='#strip';face.uv=[0,0,16,16];}
}
box('carbon',.55,-8,1,14.9,32,14.5);
box('ruby',.22,-7.3,.62,15.56,30.96,14.9);
box('ink',.68,-7.26,.4,14.64,30.62,.26);
box('graphite',1,-7.1,.24,14,9.12,.27);
box('navy',1.33,2,.29,10.05,16.9,.26);
box('ruby',1,19.36,.27,14,3.54,.18);
strip(1.02,22.29,.08,13.96,.47);
strip(1.02,19.36,.08,13.96,.47);
for(let i=0;i<5;i++)box(i%2?'ivory':'snow',3+i*2.15,20.31,.04,1.52,1.56,.23,-22.5);
for(let row=0;row<4;row++){
 const y=2.44+row*4.06;
 box('edge',1.36,y,.08,9.82,.33,.2);
 for(let i=0;i<4;i++){
   const x=1.77+i*2.38,col=['gold','lime','mint','orange','sky','ruby','pink'][(i+2*row)%7];
   box(col,x,y+.52,.16,1.71,2.38,.13);
   box('ivory',x,y+1.35,.07,1.71,.56,.11);
   box('silver',x+.27,y+2.86,.13,1.14,.28,.14);
   box('ink',x+.17,y+.39,.05,1.37,.31,.12);
 }
}
for(let x of [11.28,14.79])box('steel',x,2,.1,.28,17,.4);
box('teal',11.92,14.41,.11,2.55,3.5,.24);
for(let j=0;j<3;j++)box('mint',12.15,15+j*.82,.04,j===1?1.12:2,.26,.1);
for(let i=0;i<12;i++)box(i===11?'mint':'silver',11.97+i%3*.84,9.18+Math.floor(i/3)*1.09,.06,.65,.73,.36);
box('steel',11.93,6.21,.06,2.51,1.47,.34);box('ink',12.11,6.78,0,2.13,.37,.12);
box('ink',1.73,-5.51,.1,9.97,5.97,.31);box('steel',2,-1.23,.04,9.48,1.37,.17);
strip(2.12,-4.95,.01,9.22,.25);
for(let j=0;j<7;j++)box('ink',12.16,-5.88+j*.81,.05,2.1,.44,.27);
for(let x of [.1,15.77]){
 box('ivory',x,12.41,2.13,.13,3.31,11.86);
 for(let j=0;j<6;j++)box('graphite',x,-5.8+j*.8,4,.13,.36,9.34);
}
device('vending',.42,.19,158);
models.vending.textures.strip='minetopia:item/chase';
models.computer_shell={...models.computer,elements:models.computer.elements.filter((e,i)=>i>1 && i<models.computer.elements.length-5)};
import {interfaceArt} from './interface.mjs';
interfaceArt(models,extras,png,display);
// Public litter bin. Separate block and item textures keep each in its own atlas.
parts=[];
box('ink',1.3,0,1.3,13.4,1,13.4);
box('carbon',.92,.88,.92,14.16,9.95,14.16);
for(const x of [.78,14.27])for(const z of [.78,14.27])box('steel',x,1.05,z,.95,9.5,.95);
for(const x of [.66,15.08])for(let i=0;i<6;i++)box('graphite',x,1.2,2.1+i*2.08,.26,9,1.23);
for(const z of [.75,15.04]){
 for(const x of [2.4,3.8,11.38,12.78])box('graphite',x,1.27,z,.86,8.35,.21);
 box('verdant',4.82,2.27,z,6.36,6.88,.21);
}
box('steel',.54,10,.54,14.92,.68,14.92);
box('mint',.45,10.68,.45,15.1,.26,15.1);
box('ink',.85,10.94,2.08,14.3,3.12,11.84);
for(const x of [.57,13.87])box('graphite',x,10.94,.76,1.56,3.16,14.48);
for(const z of [1.73,13.92])box('carbon',2.14,11,z,11.72,.49,.35);
box('graphite',.25,14,.25,15.5,.74,15.5);
box('steel',.65,14.74,.65,14.7,.64,14.7);
box('edge',1.38,15.38,1.38,13.24,.62,13.24);
for(const z of [.58,15.25]){
 box('mint',5.51,7.15,z,4.98,.59,.17);
 box('mint',7.08,7.74,z,1.84,.5,.17);
 box('snow',6,3.43,z,4,.5,.17);
 for(const x of [6,7.75,9.5])box('snow',x,3.93,z,.5,2.84,.17);
}
for(const x of [.43,15.24])box('silver',x,8.34,5.3,.33,.72,5.4);
device('trashcan',.72,.34,146);
export const bin=models.trashcan;
delete models.trashcan;
// Leave holes for retired trash and filler art. Existing custom model data stays stable.
const ids=Object.keys(models);
ids.splice(ids.indexOf('cuffs'),0,...Array(27).fill(null));
ids.splice(ids.indexOf('food_apple'),0,...Array(12).fill(null));
const bases=['iron_hoe','iron_hoe','iron_nugget','snowball','brown_shulker_box','lime_dye','blaze_rod','brick',...Array(ids.length-14).fill('paper'),...JSON.parse(fs.readFileSync('interface.json')).food];
import {expansion} from './expansion.mjs';
box.last=n=>parts.slice(-n);
export const machines=expansion(models,box,()=>{let result=parts;parts=[];return result;},display);
import {cityArt} from './city-art.mjs';
cityArt(models,extras,png,display);
// Remove neighbor-culling hints from free-standing meshes. Imported planes
// need a reverse face too, especially wings and door panels viewed from inside.
const processed=new Set();
for(const m of Object.values(models)){
 if(!Object.values(m.textures||{}).some(v=>v.includes('item/garage/')))continue;
 for(const part of m.elements){
   if(processed.has(part))continue;
   processed.add(part);
   for(const f of Object.values(part.faces)){delete f.cullface;delete f.tintindex;}
   for(const [axis,a,b] of [[0,'east','west'],[1,'up','down'],[2,'south','north']]){
      if(part.from[axis]!==part.to[axis])continue;
      if(!part.faces[a]&&!part.faces[b])continue;
      part.faces[a]??=structuredClone(part.faces[b]);
      part.faces[b]??=structuredClone(part.faces[a]);
      part.from[axis]=Math.max(-16,part.from[axis]-.008);
      part.to[axis]=Math.min(32,part.to[axis]+.008);
   }
 }
}
// Separate the rolling axle at the centreline. Rebase cuboids and
// rotation origins together so turning never sweeps a tyre across the car.
for(const id of ['mustang','corvette','ram','compact','atlas','summit','formula','charger','royal','gto']){
  const axle=models['axle_'+id+'_front'];
  // ItemDisplay rotates model X and Z by 180 degrees before applying the hub offsets.
  for(const [side,sign] of [['left',1],['right',-1]]){
    const wheel=structuredClone(axle);
    wheel.elements=wheel.elements.filter(e=>sign*(e.from[0]+e.to[0]-16)>0);
    if(wheel.elements.length*2!==axle.elements.length)throw Error('Axle split '+id);
    const pivot=(Math.min(...wheel.elements.map(e=>e.from[0]))+Math.max(...wheel.elements.map(e=>e.to[0])))/2;
    for(const e of wheel.elements)for(const p of [e.from,e.to,e.rotation?.origin].filter(Boolean))p[0]+=8-pivot;
    models['wheel_'+id+'_'+side]=wheel;
  }
}
const extra=JSON.parse(fs.readFileSync('expansion.json'));
for(const [id,base] of Object.entries(extra)){
  if(!models[id] || ids.includes(id))throw Error('Missing or duplicate '+id);
  ids.push(id);bases.push(base);
}
{
  const root='../target/universal/';
  function put(file,content) {
    fs.mkdirSync(path.dirname(root+file),{recursive:true});
    fs.writeFileSync(root+file,Buffer.isBuffer(content)?content:JSON.stringify(content,(_,v)=>typeof v==='number'?Math.round(v*10000)/10000:v));
  }
  sounds(put);
  for(const [id,machine] of Object.entries(machines)){
    const variants={};
    // A stair can occlude the support block, the wall on its high side,
    // and a second wall on an inside corner. Cover those planes only on
    // placed blocks. Inventory models remain compact.
    const atm=id==='red_sandstone_stairs';
    for(const half of ['bottom','top'])for(const shape of ['straight','inner_left','inner_right','outer_left','outer_right']){
      const name=id+'_'+half+(shape.startsWith('inner')?'_'+shape:'');
      for(const [face,y] of Object.entries({north:0,east:90,south:180,west:270}))
        variants['facing='+face+',half='+half+',shape='+shape]={model:'minetopia:block/'+name,y:atm?(y+90)%360:y};
      if(shape.startsWith('outer'))continue;
      box('graphite',0,0,0,16,.18,16);
      if(half==='top'||atm)box('steel',0,15.95,0,16,.05,16);
      if(atm){
         box('graphite',0,0,0,.09,16,16);
         box('graphite',15.91,0,0,.09,16,16);
         box('carbon',0,0,0,16,16,.08);
         for(const x of [.09,14.61])box('steel',x,.18,14.65,1.3,15.77,1.35);
      }else{
         box('ink',0,0,0,16,16,.13);
         box('graphite',.25,.18,.13,15.5,15.54,.12);
         box('teal',.3,14.99,.25,15.4,.51,.07);
         for(const x of [.4,15.29])box('steel',x,.19,.33,.31,.05,15.2);
         // A backlit contactless mark above the counter.
         for(let i=0;i<3;i++){
            const x=6.1+i*1.61;
            box('mint',x,10.48-i*.48,.25,.58,1.28+i*.96,.07);
            for(const y of [9.97-i*.48,11.76+i*.48])box('mint',x-.49,y,.25,.54,.51,.07);
         }
      }
      if(shape.startsWith('inner')){
         const left=shape==='inner_left';
         if(atm)box('carbon',0,0,left?15.98:0,16,16,.02);
         else box('graphite',left?0:15.94,0,0,.06,16,16);
      }
      put('assets/minetopia/models/block/'+name+'.json',{textures:{skin:'minetopia:block/bin',particle:'minetopia:block/bin'},elements:[...machine.elements,...parts]});
      parts=[];
    }
    put('assets/minecraft/blockstates/'+id+'.json',{variants});
    put('assets/minetopia/models/item/'+id+'.json',machine);
    put('assets/minecraft/items/'+id+'.json',{model:{type:'minecraft:model',model:'minetopia:item/'+id}});
    put('legacy/assets/minecraft/models/item/'+id+'.json',{parent:'minetopia:item/'+id});
  }
  const variants={};
  for(const [facing,y] of Object.entries({north:0,east:90,south:180,west:270,up:0,down:180}))
    variants['facing='+facing]={model:'minetopia:block/trashcan',y};
  put('assets/minecraft/blockstates/dropper.json',{variants});
  put('assets/minetopia/textures/block/bin.png',images);
  box('ink',0,0,0,16,.28,16);
  box('graphite',0,15.97,0,16,.03,16);
  for(const x of [0,15.54])for(const z of [0,15.54])box('steel',x,.28,z,.46,15.69,.46);
  put('assets/minetopia/models/block/trashcan.json',{textures:{skin:'minetopia:block/bin',particle:'minetopia:block/bin'},elements:[...bin.elements,...parts]});
  parts=[];
  put('assets/minetopia/models/item/trashcan.json',bin);
  put('assets/minecraft/items/dropper.json',{model:{type:'minecraft:model',model:'minetopia:item/trashcan'}});
  put('legacy/assets/minecraft/models/item/dropper.json',{parent:'minetopia:item/trashcan'});
  for(const [path,data] of Object.entries(extras))put(path,data);
  put('pack.mcmeta',{
    pack:{description:'Minetopia 1.9.5 • City services • Java 1.21–26.4',
      pack_format:34,supported_formats:[34,104],min_format:34,max_format:104},
    overlays:{entries:[{directory:'legacy',formats:[34,42],min_format:34,max_format:42}]}
  });
  put('assets/minetopia/textures/item/palette.png',vehicleMaterial(images));
  put('assets/minetopia/textures/item/garage/trim.png',vehicleMaterial(images));
  // Bake the supplied CIT paint masks once, avoiding coplanar faces on displays.
  for(const [id,body,tyre] of [['atlas','319778','f8bd56'],['summit','3596eb','d4e5ef'],['formula','ff3c26','ffcf3d'],['gto','da3022','f7eacf'],['falcon','245977',''],['rescue','fef4ef','']]){
    for(const [part,tint] of [['body',body],['tyre',tyre]]){
      if(!tint)continue;
      const src=id==='gto'?'ferrari_250_gto'+(part==='tyre'?'_weels':''):
        ['falcon','rescue'].includes(id)?'heli_base_front':id==='formula'?'f1_2023_'+(part==='body'?'base':'weels')+'_base':'urusmodelnewtexture_'+(part==='body'?'base':'wheels');
      const read=s=>PNG.sync.read(fs.readFileSync('garage/'+src+s+'.png'));
      const paint=read('_color'),detail=read('_non_color'),rgb=Buffer.from(tint,'hex');
      if(detail.width!==paint.width||detail.height!==paint.height)throw Error(src);
      for(let i=0;i<paint.data.length;i+=4){
        if(paint.data[i+3]){
          for(let c=0;c<3;c++)detail.data[i+c]=Math.min(255,Math.round(paint.data[i+c]*rgb[c]/213));
          detail.data[i+3]=255;
        }
      }
      put('assets/minetopia/textures/item/garage/'+id+'_'+part+'.png',vehicleMaterial(PNG.sync.write(detail)));
    }
  }
  for(const [name,source] of Object.entries({charger_body:'dodge_charger_70_base_original_black',charger_tyre:'dodge_charger_70_weels_original_black',royal_body:'rollsroyce_body_red',royal_tyre:'rollsroyce_wheels'}))
    put('assets/minetopia/textures/item/garage/'+name+'.png',vehicleMaterial(fs.readFileSync('garage/'+source+'.png')));
  for(const file of fs.readdirSync('garage').filter(s=>s.endsWith('.png'))) {
    if(/^(f1_2023_|urusmodelnewtexture_|ferrari_|heli_|dodge_charger|rollsroyce)/.test(file))continue;
    const bytes=fs.readFileSync('garage/'+file);
    put('assets/minetopia/textures/item/garage/'+file,/^(ford_|corvette_|dodge_|eend)/.test(file)?vehicleMaterial(bytes):bytes);
  }
  for(const id of ids.filter(Boolean)){
    put('assets/minetopia/models/item/'+id+'.json',models[id]);
    const direct=name=>({type:'minecraft:model',model:'minetopia:item/'+name});
    let model=direct(id);
    if(id.startsWith('note_')){
      const entries=[[8,'_fold'],[32,'_bundle']].map(([threshold,suffix])=>{
        put('assets/minetopia/models/item/'+id+suffix+'.json',models[id+suffix]);
        return {threshold,model:direct(id+suffix)};
      });
      model={type:'minecraft:range_dispatch',property:'minecraft:count',normalize:false,fallback:model,entries};
    }
    put('assets/minetopia/items/'+id+'.json',{model});
  }
  for(const base of new Set(bases)){
    const vanilla=base.endsWith('_block')?{parent:'minecraft:block/'+base}:base==='piston'?{parent:'minecraft:block/piston_inventory'}:base==='brown_shulker_box'?{parent:'minecraft:item/template_shulker_box',textures:{particle:'minecraft:block/brown_shulker_box'}}:
      {parent:base==='iron_hoe'||base.endsWith('_sword')?'minecraft:item/handheld':'minecraft:item/generated',textures:{layer0:'minecraft:item/'+base}};
    put('legacy/assets/minetopia/models/item/base_'+base+'.json',vanilla);
    const overrides=[];
    for(const [index,b] of bases.entries())if(b===base){
      overrides.push({predicate:{custom_model_data:62101+index},model:'minetopia:item/'+(ids[index] || 'base_'+base)});
      if(bases[index+1]!==b)overrides.push({predicate:{custom_model_data:62102+index},model:'minetopia:item/base_'+base});
    }
    put('legacy/assets/minecraft/models/item/'+base+'.json',{...vanilla,overrides});
  }
}
console.log(ids.filter(Boolean).map(i=>i+' '+models[i].elements.length).join(', '));
