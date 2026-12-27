// Orthographic model proof. Render the same cuboids and UVs as the overlay.
import fs from 'node:fs';
import {png,models,atlas,axles,bin,machines} from './models.mjs';
import {createRequire} from 'node:module';
const {PNG}=createRequire(import.meta.url)(process.env.PNGJS || 'pngjs');
const textures={'minetopia:item/palette':{data:atlas,width:128,height:128}};
textures['minetopia:item/chase']=PNG.sync.read(fs.readFileSync('../target/universal/assets/minetopia/textures/item/chase.png'));
textures['minetopia:item/signal']=PNG.sync.read(fs.readFileSync('../target/universal/assets/minetopia/textures/item/signal.png'));
for(let f of fs.readdirSync('../target/universal/assets/minetopia/textures/item/garage').filter(s=>s.endsWith('.png'))){
 textures['minetopia:item/garage/'+f.slice(0,-4)]=PNG.sync.read(fs.readFileSync('../target/universal/assets/minetopia/textures/item/garage/'+f));
}
let w=1480,h=1080,buf=Buffer.alloc(w*h*4),zbuf=new Float32Array(w*h).fill(-1e8);
for(let y=0;y<h;y++)for(let x=0;x<w;x++){
  const i=(y*w+x)*4, t=1-y/h, v=(x%48==0||y%48==0)?2:0;
  buf.set([17+11*t+v,24+13*t+v,34+14*t+v,255],i);
}
const rot=(x,y,a)=>[x*Math.cos(a)-y*Math.sin(a),x*Math.sin(a)+y*Math.cos(a)];
const rad=x=>x*Math.PI/180;
function render(id,cx,cy,scale,yaw,roll=0,pitch=16,dy=0,dz=0,dx=0){
  if(id.endsWith('_sport')&&axles[id.slice(0,-6)]){
    const car=id.slice(0,-6),[front,rear,radius]=axles[car];
    render('axle_'+car+'_front',cx,cy,scale,yaw,roll,pitch,radius/.15,-front/.15);
    render('axle_'+car+'_rear',cx,cy,scale,yaw,roll,pitch,radius/.15,rear/.15);
    id='drive_'+id;
  }
  for(const part of models[id].elements){
    function vertex(i){
      let [x,y,z]=part.from.map((a,n)=>(i&(1<<n))?part.to[n]:a);
      const r=part.rotation;
      if(r){
        const [u,v,d]=r.origin;
        if(r.axis==='x'){[y,z]=rot(y-v,z-d,rad(r.angle));y+=v;z+=d}
        if(r.axis==='y'){[z,x]=rot(z-d,x-u,rad(r.angle));z+=d;x+=u}
        if(r.axis==='z'){[x,y]=rot(x-u,y-v,rad(r.angle));x+=u;y+=v}
      }
      x+=dx;y+=dy;z+=dz;
      const base=id.replace(/^(axle|drive|wheel)_/,'').split('_')[0];
      y=8+(y-8)*(({mustang:2.94,corvette:2.72,charger:2.83,royal:2.52,gto:3.06,atlas:2.76,summit:2.76})[base]||2.4)/2.4;
      [x,y]=rot(x-8,y-8,rad(roll));
      [x,z]=rot(x,z-8,rad(-yaw));
      [y,z]=rot(y,z,rad(pitch));
      return [cx+scale*x,cy-scale*y,z];
    }
    for(const [a,b,c,k,side] of [[4,5,6,.83,'south'],[1,0,3,1.02,'north'],[6,7,2,1.26,'up'],[0,1,4,.55,'down'],[0,4,2,.81,'west'],[5,1,7,.81,'east']]){
      const f=part.faces[side];if(!f)continue;
      const uv=f.uv, tex=textures[models[id].textures[f.texture.slice(1)]];
      const o=vertex(a),u=vertex(b).map((v,i)=>v-o[i]),v=vertex(c).map((v,i)=>v-o[i]);
      const det=u[0]*v[1]-u[1]*v[0];if(det>-.001)continue;
      let min=n=>Math.floor(o[n]+Math.min(0,u[n])+Math.min(0,v[n])),max=n=>Math.ceil(o[n]+Math.max(0,u[n])+Math.max(0,v[n]));
      for(let y=min(1);y<=max(1);y++)for(let x=min(0);x<=max(0);x++){
        let dx=x-o[0],dy=y-o[1],s=(dx*v[1]-dy*v[0])/det,t=(dy*u[0]-dx*u[1])/det;
        if(s<0||t<0||s>1||t>1||x<0||x>=w||y<0||y>=h) continue;
        const index=y*w+x,z=o[2]+s*u[2]+t*v[2];
        if(z<zbuf[index])continue;
        let U=s,V=1-t;
        for(let angle=f.rotation||0;angle>0;angle-=90)[U,V]=[V,1-U];
        const px=Math.max(0,Math.min(tex.width-1,Math.floor((uv[0]+(uv[2]-uv[0])*U)*tex.width/16)));
        const py=Math.max(0,Math.min(tex.height-1,Math.floor((uv[1]+(uv[3]-uv[1])*V)*tex.height/16)));
        const j=(py*tex.width+px)*4;
        if(tex.data[j+3]<25)continue;
        zbuf[index]=z;
        for(let i=0;i<3;i++)buf[index*4+i]=Math.min(255,tex.data[j+i]*k);
      }
    }
  }
}
render('mustang_sport',365,285,20,126,0,20);
render('corvette_sport',1090,285,20,224,0,20);
render('compact_sport',365,695,22,224,0,20);
render('ram_sport',1090,695,19,126,0,20);
for(const [i,id] of ['gasoline','v8','transmission','brakes','injection','tank','spoiler'].entries())
  render(id,115+i*208,950,11.8,-42,0,22);
fs.writeFileSync('../target/Minetopia-Garage.png',png(w,h,buf));

w=1510;h=510;
buf=Buffer.alloc(w*h*4);zbuf=new Float32Array(w*h).fill(-1e8);
for(let i=0;i<w*h;i++)buf.set([20,32,47,255],i*4);
render('camera_base',253,252,25,142,0,19);
render('camera',253,252,25,142,0,19);
render('computer',777,254,18,153,0,22);
render('vending',1240,250,13,150,0,13);
fs.writeFileSync('../target/Minetopia-Security.png',png(w,h,buf));

w=720;h=368;
buf=Buffer.alloc(w*h*4);zbuf=new Float32Array(w*h).fill(-1e8);
for(let i=0;i<w*h;i++)buf.set([20,32,47,255],i*4);
models.trashcan=bin;
render('trashcan',183,184,15.5,145,0,19);
render('trashcan',542,184,15.5,-25,0,15);
fs.writeFileSync('../target/Minetopia-Trash.png',png(w,h,buf));

Object.assign(models,machines);
w=1536;h=1260;
buf=Buffer.alloc(w*h*4);zbuf=new Float32Array(w*h).fill(-1e8);
for(let i=0;i<w*h;i++)buf.set([25,36,49,255],i*4);
for(let [id,x,y,k,yaw] of [
 ['atlas',258,242,14,133],['summit',750,242,14,225],['formula',1262,232,13,134],
 ['falcon',370,576,14,137],['rescue',1134,576,14,225],
 ['red_sandstone_stairs',173,777,14,26],['purpur_stairs',487,708,23,35],['lucky_kit',783,912,13,157],['lucky_bag',1073,780,16,152],['compact_ammo',1360,780,13,155],
 ['smg',254,1090,17,161],['marksman',750,1090,17,162],['knife',1091,1087,15,151],['combat_knife',1254,1087,15,151],['baton',1421,1089,15,155]
])render(id,x,y,k,yaw,0,18);
fs.writeFileSync('../target/Minetopia-Expansion.png',png(w,h,buf));

const fleet=['mustang','corvette','ram','compact','atlas','summit','formula','charger','royal','gto','falcon','rescue'];
w=1440;h=2160;
buf=Buffer.alloc(w*h*4);zbuf=new Float32Array(w*h).fill(-1e8);
buf.fill(Buffer.from([25,36,49,255]));
for(const [row,id] of fleet.entries()){
 const scale=['rescue','falcon'].includes(id)?7.4:id==='formula'?8.1:9;
 for(const [col,angle] of [135,225,315,45].entries()){
   const x=180+360*col,y=128+row*180;
   render(id,x,y,scale,angle,0,15);
   let count=0;
   for(let j=y-128;j<y+52;j++)for(let i=x-180;i<x+180;i++)if(zbuf[j*w+i]>-1e8)count++;
   if(count<2300)throw Error('Missing silhouette '+id+' / '+angle);
 }
}
fs.writeFileSync('../target/Minetopia-Fleet.png',png(w,h,buf));

w=1400;h=800;buf=Buffer.alloc(w*h*4);zbuf=new Float32Array(w*h).fill(-1e8);
buf.fill(Buffer.from([25,36,49,255]));
render('falcon',349,404,15,112,0,12);
render('rescue',1050,404,15,249,0,12);
['vitamin_a','vitamin_b','vitamin_c','vitamin_d','vitamin_e','color_voucher'].forEach((id,i)=>render(id,125+i*220,637,14,22,0,12));
fs.writeFileSync('../target/Minetopia-Collection.png',png(w,h,buf));

w=1400;h=800;buf=Buffer.alloc(w*h*4);zbuf=new Float32Array(w*h).fill(-1e8);
buf.fill(Buffer.from([25,36,49,255]));
render('riviera',335,422,34,120,0,11);render('sprint_sport',1040,422,34,240,0,11);
for(let i=0;i<7;i++)render(i===6?'taser':'taser_'+i,100+200*i,647,12,22,0,14);
fs.writeFileSync('../target/Minetopia-Scooters.png',png(w,h,buf));

// Client item space is turned through 180 degrees relative to the seat.
// Draw the actual split front hubs on the same side as the rear spokes.
w=1440;h=720;buf=Buffer.alloc(w*h*4);zbuf=new Float32Array(w*h).fill(-1e8);
buf.fill(Buffer.from([25,36,49,255]));
for(const [row,id,track,front,rear,radius] of [[0,'atlas',.74873,1.51764,1.51735,.39001],[1,'formula',.85868,1.5939,2.1861,.36414]]){
  for(const [col,angle] of [86,274].entries()){
    const x=360+col*720,y=285+row*360,k=row?15:18;
    render('drive_'+id,x,y,k,angle,0,6);
    render('wheel_'+id+'_left',x,y,k,angle,0,6,radius/.15,-front/.15,track/.15);
    render('wheel_'+id+'_right',x,y,k,angle,0,6,radius/.15,-front/.15,-track/.15);
    render('axle_'+id+'_rear',x,y,k,angle,0,6,radius/.15,rear/.15);
  }
}
fs.writeFileSync('../target/Minetopia-Rims.png',png(w,h,buf));
