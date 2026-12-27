// Pixel illustrations for treasury notes and public wayfinding. They live in
// the item atlas, so holding a banknote never changes a building block.
export function cityArt(models,assets,png,display){
 const font={
  A:[14,17,17,31,17,17,17],B:[30,17,17,30,17,17,30],C:[15,16,16,16,16,16,15],
  D:[30,17,17,17,17,17,30],E:[31,16,16,30,16,16,31],F:[31,16,16,30,16,16,16],
  G:[15,16,16,19,17,17,15],M:[17,27,21,21,17,17,17],P:[30,17,17,30,16,16,16],
  R:[30,17,17,30,20,18,17],S:[15,16,16,14,1,1,30],U:[17,17,17,17,17,17,14],
  H:[17,17,17,31,17,17,17],I:[31,4,4,4,4,4,31],K:[17,18,20,24,20,18,17],
  L:[16,16,16,16,16,16,31],N:[17,25,25,21,19,19,17],O:[14,17,17,17,17,17,14],
  T:[31,4,4,4,4,4,4],W:[17,17,17,21,21,21,10],Y:[17,17,10,4,4,4,4],
  $:[4,15,20,14,5,30,4],1:[2,6,2,2,7],2:[7,1,7,4,7],5:[7,4,7,1,7],0:[7,5,5,5,7]
 };
 function canvas(w,h){
   const data=Buffer.alloc(w*h*4);
   function rect(x,y,a,b,c){
     const rgba=Buffer.from(c+'ff','hex');
     for(let v=y;v<y+b;v++)for(let u=x;u<x+a;u++)if(u>=0&&v>=0&&u<w&&v<h)rgba.copy(data,4*(v*w+u));
   }
   function letter(k,x,y,scale,c){
     const rows=font[k], width=rows.length===7?5:3;
     rows.forEach((bits,j)=>{for(let i=0;i<width;i++)if(bits&(1<<(width-i-1)))rect(x+i*scale,y+j*scale,scale,scale,c);});
   }
   return {data,rect,letter,w,h};
 }
 function save(id,img,note){
   const key='minetopia:item/'+id;
   assets['assets/minetopia/textures/item/'+id+'.png']=png(img.w,img.h,img.data);
   const face={uv:[0,0,16,16],texture:'#skin'};
   const poses={gui:display([0,0,0],[0,0,0],1),fixed:display([0,180,0],[0,0,0],1),ground:display([15,0,0],[0,3,0],.52)};
   for(let side of ['lefthand','righthand']){
     poses['firstperson_'+side]=display([-5,-19,-9],[-1.42,3.98,-3.38],.45);
     poses['thirdperson_'+side]=display([14,8,-9],[0,1.22,0],.42);
   }
   models[id]={gui_light:'front',textures:{skin:key,particle:key},display:poses,
     elements:[{from:[0,4,7.94],to:[16,12,8.06],shade:false,faces:{south:face,north:face}}]};
 }
 for(const [amount,ink,mid,light] of [
   ['1','174135','51a86b','c8f494'],['50','773517','e79030','ffe291'],['100','365578','6e9ade','cef6ff'],
   ['500','52236a','a060c7','f3cdff'],['1000','213260','5472c9','d3eeff'],['2500','7b2843','da5271','ffcfac'],['5000','0b505f','239ca0','a1ffe3'],
   ['10000','71410d','cf8b19','fff9a4']]){
   const img=canvas(64,32),{rect:r,letter}=img;
   r(0,0,64,32,ink);r(1,1,62,30,light);r(2,2,60,28,mid);
   for(let i=3;i<61;i+=4){r(i,3,2,1,light);r(i,28,2,1,ink);}
   for(let y=5;y<28;y++)for(let x=3;x<61;x++)if((x+y*2)%7===0)r(x,y,1,1,light);
   const scale=amount.length<=3?4:amount.length===4?3:2;
   const width=(amount.length*4-1)*scale;
   let x=Math.floor((64-width)/2),y=Math.floor((32-scale*5)/2);
   if(amount.length<4){
     x+=6;
     for(let i=-6;i<=6;i++){let q=Math.min(6,10-Math.abs(i));r(9-q,15+i,2*q+1,1,ink);}
     letter('$',7,12,1,light);
   }
   r(x-1,y-2,width+2,scale*5+4,light);
   for(let c of amount){
     letter(c,x,y+1,scale,mid);letter(c,x,y,scale,ink);x+=4*scale;
   }
   for(let xx of [2,59])for(let yy of [2,27])r(xx,yy,3,3,ink);
   const id='note_'+amount;
   save(id,img,true);
   for(const [suffix,depth] of [['_fold',1.25],['_bundle',3.65]]){
     const m=structuredClone(models[id]);
     m.textures.edge='minetopia:item/bundle_edge';
     const lo=8-depth/2,hi=8+depth/2;
     const slab=m.elements[0];
     slab.from[2]=lo;slab.to[2]=hi;
     for(const side of ['east','west','up','down'])slab.faces[side]={texture:'#edge',uv:side==='up'||side==='down'?[0,0,16,10]:[0,0,10,16]};
     const strap={from:[.82,3.86,lo-.11],to:[1.85,12.14,hi+.11],faces:{}};
     for(const side of Object.keys(slab.faces))strap.faces[side]={texture:'#edge',uv:[11,0,16,16]};
     m.elements.push(strap);
     m.display.gui=display([22,-12,-6],[0,0,0],.92);
     m.gui_light='side';
     models[id+suffix]=m;
   }
 }
 const edge=canvas(16,16);
 for(let y=0;y<16;y++)for(let x=0;x<16;x++)
   edge.rect(x,y,1,1,x>=11?['91451a','ec9032','ffd27a','ffb342','b1531d'][x-11]:
     y>=10?(x%2?'f6e8c1':'b6b28f'):(y%2?'d4d7b8':'ffffdc'));
 assets['assets/minetopia/textures/item/bundle_edge.png']=png(16,16,edge.data);
 // Each building has a paired emblem and a distinct letter gradient.
 for(const [id,upper,lower,accent,deep,pict] of [
   ['bank'],['hall'],
   ['fire','FIRE','STATION','ff6534','a11634',['....r....','...ry....','.r.ryr...','.rryyrr..','rrywwyr.r','rywwwyyrr','rywwwyyr.','.rywwyr..','..ryyr...']],
   ['permit','PERMIT','CENTER','74e8c1','127577',['.wwwwww..','.wddddww.','.wwwwwww.','.wdddwww.','.wwwwyww.','.wdwyyyw.','.wwyryyw.','....rrr..','....r.r..']],
   ['police','CITY','POLICE','6acbff','2353b2',['....y....','yyywwwyyy','ydddwyddy','ydyyyyydy','yddwwwddy','.ydwwwdy.','.ydwdwdy.','..ydddy..','...yyy...']],
   ['prison','CITY','PRISON','e7a667','9c4a26',['..wwwww..','.ww...ww.','.w.....w.','yyyyyyyyy','yrrrrrrry','yrrrddrry','yrrrddrry','yrrrrrrry','yyyyyyyyy']],
   ['building','BUILDING','CENTER','ffbc3d','b45115',['.....ww..','....wwww.','...wwddww','..wwdddw.','...yd.w..','..yy.....','.yy......','yy.......','y........']],
   ['warehouse','WARE','HOUSE','a5e861','34704a',['...yy....','..yrry...','...gg....','wwwwwwwww','ydddddddy','yydddddyw','ydyydyyry','yddyydddy','yyyyyyyyy']]
 ]){
   const bank=id==='bank';
   const img=canvas(128,64),{rect:r,letter}=img;
   const border=bank?'102e3e':'332145',shadow=deep||(bank?'18575c':'7c3724'),glow=bank?'87f7de':'fff281';
   function sparkle(x,y,c){r(x-2,y,5,1,c);r(x,y-2,1,5,c);r(x,y,1,1,'fffbe3');}
   function word(text,y,size,colors){
     let start=Math.floor((128-(text.length*6-1)*size)/2);
     const shape=(dx,dy,color)=>[...text].forEach((ch,i)=>letter(ch,start+i*6*size+dx,y+dy,size,color));
     for(let a=-2;a<=2;a++)for(let b=-2;b<=size+3;b++)shape(a,b,border);
     for(let a=1;a<=size+1;a++)shape(0,a,shadow);
     for(let i=0;i<text.length;i++)for(let j=0;j<7;j++){
       const bits=font[text[i]][j];
       for(let k=0;k<5;k++)if(bits&(16>>k)){
         const u=start+(i*6+k)*size,v=y+j*size;
         r(u,v,size+1,size+1,colors[j]);
         if(j===0 || !(font[text[i]][j-1]&(16>>k)))r(u,v,size+1,1,'fffbe5');
         r(u,v,1,size,glow);
       }
     }
   }
   function coin(x,y,k){
     for(let i=0;i<k;i++){
       let v=y-4*i;r(x,v,17,6,'633316');r(x+1,v,15,5,'cf6c13');r(x+1,v,15,2,'ffd938');
       r(x+4,v+1,3,3,'fffba0');r(x+13,v+1,1,4,'a55411');
     }
     r(x+2,y-k*4+3,13,2,'fff67b');
   }
   if(bank){
     for(let x=19;x<110;x+=7){
       let y=14+((x*13)%14);r(x,y,7,51-y,border);r(x+1,y+1,5,25,'266983');
       for(let j=0;j<4;j++)r(x+2,y+2+j*3,2,1,'90edfa');
     }
     for(const side of [0,1]){
       let x=side?100:10;
       for(let y=-10;y<=10;y++){
         let q=Math.min(10,15-Math.abs(y));
         r(x+9-q,22+y,2*q+1,1,'8f4e1f');r(x+10-q,21+y,2*q-1,1,'ffdc39');
       }
       letter('$',x+5,15,2,'af5816');
     }
     word('CITY',5,2,['fffbb0','fff180','ffea5b','ffd143','ffb62c','f49723','ee821f']);
     word('BANK',22,4,['bafff7','7ef5d6','50e6cf','2bd7ba','18bbaa','11a499','00848c']);
     coin(3,50,3);coin(108,50,4);coin(15,53,2);coin(96,53,2);
     r(29,55,70,2,'c8902c');r(30,55,68,1,'fff59a');
   }else if(id==='hall'){
     for(let i=0;i<20;i++){r(62-i*2,3+i,4+i*4,2,border);r(63-i*2,4+i,2+i*4,1,'a64940');}
     for(let x of [18,100]){
       r(x,20,10,34,border);r(x+1,20,8,33,'dd9963');r(x+3,22,3,32,'fff3c9');
       r(x-3,19,16,3,'ffa331');r(x-4,51,18,4,'f7c074');
     }
     r(17,54,94,4,border);r(15,54,98,2,'eda647');r(18,53,92,1,glow);
     word('TOWN',10,3,['fffec9','fff188','ffe358','ffcf35','ffb729','f59627','eb7520']);
     word('HALL',31,3,['fffbe2','fff1cf','ffcf85','ffaf52','f78d35','f47228','e45230']);
     for(const x of [5,105])for(let i=0;i<4;i++){r(x+i*2,49-i*3,10,9,'286045');r(x+i*2,49-i*3,9,3,'8db53a');}
   }else{
     const gradient=(a,b)=>Array.from({length:7},(_,i)=>Buffer.from([...Buffer.from(a,'hex')].map((v,c)=>Math.round(v+(Buffer.from(b,'hex')[c]-v)*i/6))).toString('hex'));
     r(17,21,94,29,border);r(18,23,92,27,deep);
     r(20,25,88,23,'17243a');r(25,51,78,3,border);r(28,52,72,1,accent);
     for(const x of [3,107]){
        r(x-1,21,20,23,border);r(x,22,18,21,deep);r(x,22,18,1,accent);
        pict.forEach((row,j)=>[...row].forEach((ch,i)=>{
           if(ch!=='.')r(x+2*i,24+j*2,2,2,({d:'1a2941',r:'ed452d',w:'fffbe1',y:'ffd44c',g:'78c352'})[ch]);
        }));
     }
     word(upper,6,2,gradient('fffde4','ffd175'));
     word(lower,25,lower.length>5?2:3,gradient('ffffff',accent));
     if(lower.length>5)for(let i=0;i<5;i++)r(34+i*13,45,8,2,accent);
   }
   for(const [x,y] of [[6,13],[37,8],[91,7],[121,26],[4,32],[114,9],[64,59]])sparkle(x,y,glow);
   save(id+'_board',img,false);
 }
}
