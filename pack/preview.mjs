// Orthographic model proof. Render the same cuboids and UVs as the overlay.
import fs from 'node:fs';
import {png,models,atlas} from './models.mjs';
let w=1440,h=800,buf=Buffer.alloc(w*h*4),zbuf=new Float32Array(w*h).fill(-1e8);
for(let y=0;y<h;y++)for(let x=0;x<w;x++){
  const i=(y*w+x)*4, t=1-y/h, v=(x%48==0||y%48==0)?2:0;
  buf.set([17+11*t+v,24+13*t+v,34+14*t+v,255],i);
}
const rot=(x,y,a)=>[x*Math.cos(a)-y*Math.sin(a),x*Math.sin(a)+y*Math.cos(a)];
const rad=x=>x*Math.PI/180;
function render(id,cx,cy,scale,yaw,roll=0,pitch=16){
  for(const part of models[id].elements){
    function vertex(i){
      let [x,y,z]=part.from.map((a,n)=>(i&(1<<n))?part.to[n]:a);
      const r=part.rotation;
      if(r){
        const [u,v]=r.origin;
        [x,y]=rot(x-u,y-v,rad(r.angle));x+=u;y+=v;
      }
      [x,y]=rot(x-8,y-8,rad(roll));
      [x,z]=rot(x,z-8,rad(-yaw));
      [y,z]=rot(y,z,rad(pitch));
      return [cx+scale*x,cy-scale*y,z];
    }
    const uv=part.faces.south.uv;
    for(const [a,b,c,k] of [[4,5,6,1],[0,1,2,.75],[2,3,6,1.22],[0,1,4,.52],[0,2,4,.77],[1,3,5,.75]]){
      const o=vertex(a),u=vertex(b).map((v,i)=>v-o[i]),v=vertex(c).map((v,i)=>v-o[i]);
      const det=u[0]*v[1]-u[1]*v[0];if(Math.abs(det)<.001)continue;
      let min=n=>Math.floor(o[n]+Math.min(0,u[n])+Math.min(0,v[n])),max=n=>Math.ceil(o[n]+Math.max(0,u[n])+Math.max(0,v[n]));
      for(let y=min(1);y<=max(1);y++)for(let x=min(0);x<=max(0);x++){
        let dx=x-o[0],dy=y-o[1],s=(dx*v[1]-dy*v[0])/det,t=(dy*u[0]-dx*u[1])/det;
        if(s<0||t<0||s>1||t>1||x<0||x>=w||y<0||y>=h) continue;
        const index=y*w+x,z=o[2]+s*u[2]+t*v[2];
        if(z<zbuf[index])continue;
        zbuf[index]=z;
        const j=4*(Math.floor(uv[0]*8+s*14)+128*Math.floor(uv[1]*8+t*14));
        for(let i=0;i<3;i++) buf[index*4+i]=Math.min(255,atlas[j+i]*k);
      }
    }
  }
}
render('carbine',465,222,27,-19,7);
render('suitcase',1115,229,26,-32,0);
render('pistol',247,582,27,-24,8);
render('ammo',550,565,16,-24,-9);
render('bullet',560,730,12,-22,4);
render('kit',857,610,18,-29,0);
render('pass',1160,598,16,-24,9);
render('wand',1342,608,17,-24,-19);
fs.writeFileSync('../target/Minetopia-Models.png',png(w,h,buf));
