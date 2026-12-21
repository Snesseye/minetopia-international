// Synthesize short, overlapping engine strokes in mono, then encode to Vorbis.
import {spawnSync} from 'node:child_process';
const tau=2*Math.PI;
export function sounds(put){
 const defs={};
 for(let [key,duration] of [['start',.78],['run',.59],['stop',.56]]){
  const rate=44100,n=Math.floor(duration*rate),buf=Buffer.alloc(n*2);
  let seed=866,phase=0,air=0;
  for(let i=0;i<n;i++){
   let t=i/rate,x=t/duration;
   let f=key==='start'?(t<.26?28:82+53*Math.exp(-(t-.26)*7)):key==='stop'?82-53*x:84;
   phase+=tau*(f+1.6*Math.sin(t*21)+1.4*Math.cos(t*37))/rate;
   seed=1664525*seed+1013904223>>>0;
   let noise=seed/2147483648-1;
   air=.89*air+.11*noise;
   let pulse=(.84+.16*Math.cos(phase*.25))*(.5*Math.sin(phase)+.23*Math.sin(phase*2+.6)+.14*Math.sin(phase*3)+.09*Math.sin(phase*4.5)+.19*Math.sin(phase*.5));
   pulse+=air*(.33+.18*Math.cos(phase));
   if(key==='start'&&t<.26)pulse=.38*pulse+.19*Math.sin(phase*9)*Math.max(0,Math.sin(phase))+.4*air;
   let env=Math.min(1,t/.085,(duration-t)/.09)*(key==='stop'?1-x:1);
   buf.writeInt16LE(Math.round(24500*env*Math.tanh(pulse*1.35)),i*2);
  }
  let r=spawnSync('ffmpeg',['-hide_banner','-loglevel','error','-f','s16le','-ar',String(rate),'-ac','1','-i','pipe:0','-c:a','libvorbis','-q:a','5','-f','ogg','pipe:1'],{input:buf});
  if(r.status!==0)throw Error('FFmpeg required. '+r.stderr);
  defs['engine.'+key]={sounds:['minetopia:engine/'+key]};
  put('assets/minetopia/sounds/engine/'+key+'.ogg',r.stdout);
 }
 put('assets/minetopia/sounds.json',defs);
}
