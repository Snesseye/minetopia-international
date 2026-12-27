// Resting hand projection with a 70 degree camera and the actual model UVs.
import fs from 'node:fs';
import {png,models,atlas,machines} from './models.mjs';
import {createRequire} from 'node:module';
const {PNG}=createRequire(import.meta.url)(process.env.PNGJS || 'pngjs');
const textures={'minetopia:item/palette':{data:atlas,width:128,height:128}};
textures['minetopia:item/chase']=PNG.sync.read(fs.readFileSync('../target/universal/assets/minetopia/textures/item/chase.png'));
textures['minetopia:item/signal']=PNG.sync.read(fs.readFileSync('../target/universal/assets/minetopia/textures/item/signal.png'));
for(let f of fs.readdirSync('../target/universal/assets/minetopia/textures/item/garage').filter(s=>s.endsWith('.png'))){
 textures['minetopia:item/garage/'+f.slice(0,-4)]=PNG.sync.read(fs.readFileSync('../target/universal/assets/minetopia/textures/item/garage/'+f));
}
Object.assign(models,machines);
for (let key of JSON.parse(fs.readFileSync('interface.json')).food){
 const name='food_'+key;
 textures['minetopia:item/interface/'+name]=PNG.sync.read(fs.readFileSync('../target/universal/assets/minetopia/textures/item/interface/'+name+'.png'));
}
for(const id of [...Object.keys(models),'bundle_edge'])if(id==='bundle_edge'||/^note_\d+$/.test(id)||id.endsWith('_board')){
 textures['minetopia:item/'+id]=PNG.sync.read(fs.readFileSync('../target/universal/assets/minetopia/textures/item/'+id+'.png'));
}
const cw=576,ch=324,w=cw*2,h=ch*2;
const buf=Buffer.alloc(w*h*4),zbuf=new Float32Array(w*h).fill(-1e8);
for(let y=0;y<h;y++)for(let x=0;x<w;x++){
  const i=(y*w+x)*4, ax=x%cw,ay=y%ch,t=ay/ch;
  let c=ay<ch/2?[41+32*t,69+40*t,92+50*t]:[44-t*18,64-t*16,66-t*15];
  if(ay>ch/2 && (Math.abs((ch/(ay-ch/2)*1.6)%1-.5)<.013 || Math.abs(((ax-cw/2)/(ay-ch/2)+20)%1-.5)<.009)) c=c.map(v=>v+7);
  if(ax<3||ay<3)c=[12,19,30];
  if(Math.abs(ax-cw/2)<6&&ay===ch/2||Math.abs(ay-ch/2)<6&&ax===cw/2)c=[224,233,238];
  buf.set([...c,255],i);
}
const rot=(x,y,a)=>[x*Math.cos(a)-y*Math.sin(a),x*Math.sin(a)+y*Math.cos(a)];
const rad=x=>x*Math.PI/180;
function render(id,index,paint=true,side=1){
  const cx=(index%2+.5)*cw,cy=(Math.floor(index/2)+.5)*ch;
  const pose=models[id].display[side>0?'firstperson_righthand':'firstperson_lefthand'];
  const {rotation:[pitch,yaw,roll],translation:[tx,ty,tz],scale:[size]}=pose;
  const all=[];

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
      [x,y]=rot((x-8)*size,(y-8)*size,rad(roll*side));
      [x,z]=rot(x,(z-8)*size,rad(-yaw*side));
      [y,z]=rot(y,z,rad(pitch));
      x=(x+side*tx)/16+side*.56;
      y=(y+ty)/16-.52;
      z=(z+tz)/16-.72;
      const scale=ch/(-2*z*Math.tan(rad(35)));
      return [cx+scale*x,cy-scale*y,z];
    }
    for(let i=0;i<8;i++)all.push(vertex(i));
    if(!paint)continue;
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

  const xs=all.map(p=>p[0]-cx),ys=all.map(p=>p[1]-cy);
  const a=[Math.min(...xs),Math.max(...xs),Math.min(...ys),Math.max(...ys)].map(Math.round);
  if(paint)console.log(id,side,a);
  if(a[3]>ch/2-6 || Math.max(-a[0],a[1])>ch*.665 || a[2]<-ch/2)throw new Error('Clipped '+id+' '+side+' '+a);
}
for(const id in models)if(!/^(trash|drive|axle|tile|ui)_/.test(id) && !id.includes('mayor')&&!id.includes('level')&&id!=='bullet'){
  render(id,0,false);render(id,0,false,-1);
}
const empty=Buffer.from(buf);
for(const [label,items] of Object.entries({
 'In-Hand':['smg','marksman','lucky_bag','note_1000_bundle'],
 'Hand-Vehicles':['formula','royal','rescue','charger'],
 'Hand-Items':['pass','suitcase','gasoline','purpur_stairs'],
 'Hand-Tools':['pistol','carbine','knife','combat_knife']
})){
  empty.copy(buf);zbuf.fill(-1e8);
  items.forEach((id,index)=>render(id,index));
  fs.writeFileSync('../target/Minetopia-'+label+'.png',png(w,h,buf));
}
