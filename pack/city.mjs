// Pixel grids for the private-use font, inventory tiles and standard 64x64 skins.
class Grid {
 constructor(w,h){ this.w=w;this.h=h;this.data=Buffer.alloc(w*h*4) }
 box(x,y,w,h,hex){
  let c=parseInt(hex,16);
  for(let j=y;j<y+h;j++)for(let i=x;i<x+w;i++) if(i>=0&&j>=0&&i<this.w&&j<this.h)
    this.data.set([c>>16,c>>8&255,c&255,255],(j*this.w+i)*4);
 }
 paint(x,y,rows,pal,k=1) {
  rows.forEach((s,j)=>[...s].forEach((a,i)=>{if(pal[a])this.box(x+i*k,y+j*k,k,k,pal[a])}))
 }
 copy(src,x,y,w,h,u,v,k=1) {
   for(let j=0;j<h;j++)for(let i=0;i<w;i++){
    let q=((j+y)*src.w+x+i)*4;
    if(src.data[q+3])this.box(u+i*k,v+j*k,k,k,src.data.subarray(q,q+3).toString('hex'));
   }
 }
}
const outlines='172134',light='f5fbff',accent='ef594a';
function glyphs() {
 let a=new Grid(84,12);
 const icons=[
 ['ffc633','ffec77','c37c1a',['.....##.....','....#ww#....','....#ll#....','...#wllx#...','###llxxx###.','#wlxxxxxxd#.','.#lxxxxxd#..','..#xxxxd#...','..#lxxxd#...','.#lxd#xxd#..','.#d##.##d#..','..#.....#...']],
 ['fb425e','ff8c91','b61d47',['............','.####..####.','#wlll##lllx#','#wwllxxllxx#','#llxxxxxxxx#','#xxxxxxxxxd#','.#xxxxxxxd#.','..#xxxxxd#..','...#xxxd#...','....#xd#....','.....##.....','............']],
 ['f45431','ffbf38','8079a4',['....###.....','...#www#.xx.','...#wdw#....','...#wlw#.xx.','...#wlw#....','...#wxw#.xx.','..#wwxww#...','..#wxxxw#...','..#wxxxw#...','..#dwxwd#...','...#ddd#....','....###.....']],
 ['45b980','98f88c','23715b',['............','............','.##########.','#llxxxxxxxl#','#lxxlwwlxxd#','#xxlwwwwlxd#','#lxlwwwwlxl#','#lxxlwwlxxl#','#dxxxxxxxxd#','.##########.','............','............']],
 ['ff8552','ffc25a','8a4646',['.....##.....','....#ll#.#..','...#lxxx##..','..#lxxxxd#..','.#lxxxxxxd#.','#lxxwwwwxxd#','.#dwwwwwwd#.','..#wwddww#..','..#wwdxww#..','..#wwdxww#..','..########..','............']],
 ['5fc5fa','b6f3ff','38639a',['.######.....','.#wllx#.....','.#lxlx####..','.#wllx#llx#.','.#xxxx#xxd#.','.#wllx#lxd#.','.#xxxx#xxd#.','.#wllx#lxd#.','.#xxxx#xxd#.','.#xddx#xdd#.','############','............']],
 ['47cbe7','b6fdff','4676bc',['....####....','..##wllx##..','.#xl#ll#ld#.','.#lx#ll#xx#.','#wwwllllllx#','#lx#xxxx#xx#','#lx#xxxx#xd#','#lllllllllx#','.#lx#xx#xd#.','.#dx#xx#xd#.','..##lddd##..','....####....']]
 ];
 icons.forEach(([x,l,d,rows],i)=>a.paint(i*12,0,rows,{'#':outlines,x,l,d,w:light}));
 return a;
}
function trash(){
 const a=new Grid(256,256);
 a.box(0,0,162,54,'141b29');a.box(1,1,160,52,'344155');a.box(2,2,158,50,'1b2636');
 for(let i=3;i<159;i++)if(i%10<6){a.box(i,3,1,1,'4c6076');a.box(i,50,1,1,'4c6076')}
 for(let y=5;y<49;y++)for(let x=3;x<159;x++)if((x-y+60)%8===0)a.box(x,y,1,1,'233144');
 for(let x of [6,154])for(let y of [6,46]){a.box(x,y,2,2,'556476');a.box(x,y,1,1,'8699a7')}
 for(let x of [12,143])for(let y=0;y<35;y++)a.box(x,10+y,7,1,(y%10)<5?'ea9950':'503b37');
 for(let x of [12,143])for(let y=0;y<35;y++)for(let j=0;j<7;j++)a.box(x+j,10+y,1,1,(y+j)%10<5?'ffaf4c':'332f35');
 a.box(24,8,114,38,'101824');a.box(25,9,112,36,'344356');a.box(25,10,112,34,'25344a');
 a.box(27,11,30,32,'412a38');
 a.paint(29,14,['.....www.....','....wxxxw....','.wwwwwwwwwww.','wlllllllllllw','.............','..lxxxxxxxl..','..lxdxdxdxl..','..lxdxdxdxl..','..lxdxdxdxl..','..lxdxdxdxl..','..lxxxxxxxl..','..dxxxxxxxd..','...ddddddd...'],{w:'ffefcc',l:'ff9471',x:accent,d:'9f3541'},2);
 const glyph={D:'110101101101110',R:'110101110101101',O:'111101101101111',P:'111101111100100',H:'101101111101101',E:'111100110100111',A:'010101111101101',N:'101111111111101',M:'101111111101101',T:'111010010010010'};
 function word(s,x,y,k,c){for(let ch of s){if(glyph[ch])a.paint(x,y,glyph[ch].match(/.../g),{1:c},k);x+=4*k}}
 word('DROP HERE',62,18,2,light);
 word('PERMANENT',78,32,1,'ffab78');
 a.box(62,34,11,1,'c36053');a.box(118,34,13,1,'c36053');
 return a;
}
function uniform(mayor){
 let a=new Grid(64,64);
 const pal=mayor?{s:'ac6646',h:'cd8761',d:'8d4836',k:'302831',b:'463239',g:'928283',u:'263652',j:'334b6e',o:'1a253c',t:'b42738',v:'e53c42'}:
  {s:'e6ae81',h:'ffd09b',d:'c37b55',k:'4b2929',b:'7e4030',g:'ac6540',u:'18535d',j:'23747a',o:'133441',t:'1a3043',v:'25546b'};
 Object.assign(pal,{w:light,e:'1c2434',m:'974347',l:'ffce55',y:'f7a43c',p:'212d43',q:'152033',r:'343e51'});
 // Head, fringe, ears and hair.
 a.box(0,8,32,8,pal.k);a.box(8,0,8,8,pal.b);a.box(16,0,8,8,pal.s);
 for(let x of [0,16,24]){a.box(x,8,8,2,pal.b);a.box(x+2,10,4,1,pal.b)}
 for(let x of [0,16]){a.box(x+2,12,4,3,pal.s);a.box(x+3,13,2,1,pal.d)}
 a.paint(8,8,mayor?['bbbbbkkk','kgkbbbgk','gshhhssg','skehsekg','swehh ews'.replace(' ',''),'dssddssd','kdgkkgdk','skggggks']:['bbggbbbk','bbbbbggb','kbbhbbbk','kddhhddk','kewh hwek'.replace(' ',''),'kshddhsk','bssmmssb','bhdssdhb'],pal);
 a.paint(40,8,mayor?['.bbb....','..bb....','........','........','........','........','........','........']:['...gggb.','...bbgb.','....bbb.','......bb','.......b','.......b','........','........'],pal);
 a.box(16,20,24,12,pal.u);a.box(20,16,16,4,pal.j);
 a.paint(20,20,['jwwsswwj','ujwvvwju','uojttjou','uujttjuu','ujuttujl','uujttjuy','uujvtuju','uuujjuuu','ojjlljjo','uuuyuuuu','uuouuouu','uouuuuou'],pal);
 a.box(33,21,6,1,pal.j);a.box(35,23,1,7,pal.o);
 for(let [x,y] of [[40,16],[32,48]]){
   a.box(x+4,y,8,4,pal.j);a.box(x,y+4,16,8,pal.u);a.box(x,y+12,16,1,pal.o);
   a.box(x,y+13,16,1,light);a.box(x,y+14,16,2,pal.s);
   a.box(x+4,y+4,4,1,pal.j);a.box(x+4,y+5,1,7,pal.j);
   a.box(x+5,y+11,2,1,pal.l);
 }
 for(let [x,y] of [[0,16],[16,48]]){
   a.box(x+4,y,8,4,pal.o);a.box(x,y+4,16,9,pal.p);a.box(x+4,y+4,1,8,pal.r);a.box(x,y+13,16,3,pal.q);a.box(x+5,y+13,2,1,pal.r);
 }
 return a;
}
function avatar(id,head) {
 const elements=[];
 function box(x,y,z,w,h,d,u,v,pad=0){
  let uv=(x,y,w,h)=>({texture:'#skin',uv:[x,y,x+w,y+h].map(q=>q/4)});
  const faces={north:uv(u+d,v+d,w,h),south:uv(u+2*d+w,v+d,w,h),east:uv(u,v+d,d,h),west:uv(u+d+w,v+d,d,h),up:uv(u+d,v,w,d),down:uv(u+d+w,v,w,d)};
  elements.push({from:[x-pad,y-pad,z-pad],to:[x+w+pad,y+h+pad,z+d+pad],faces});
 }
 if(head){box(4,4,4,8,8,8,0,0);box(4,4,4,8,8,8,32,0,.26)}
 else {box(4,20,6,8,12,4,16,16);box(12,20,6,4,12,4,40,16);box(0,20,6,4,12,4,32,48);box(8,8,6,4,12,4,0,16);box(4,8,6,4,12,4,16,48)}
 return {textures:{skin:'minetopia:item/'+id,particle:'minetopia:item/'+id},elements,display:{gui:{scale:[.5,.5,.5]}}};
}
export function city(models,png,fs){
 const font=glyphs(),bin=trash(),proof=new Grid(263,112);
 proof.box(0,0,263,112,'111a28');
 proof.box(6,7,251,98,'192436');
 const assets={};
 function save(path,g,blend=false){
   let buf=Buffer.from(g.data);
   if(blend)for(let i=3;i<buf.length;i+=4)if(buf[i]===255)buf[i]=254;
   assets['assets/minetopia/textures/'+path+'.png']=png(g.w,g.h,buf);
 }
 save('font/status',font);save('item/disposal',bin);
 for(const [i,id] of ['mayor','level'].entries()){
   const skin=uniform(!i);
   fs.mkdirSync('../target',{recursive:true});
   fs.writeFileSync('../target/Minetopia-'+(i?'Clerk':'Mayor')+'.png',png(skin.w,skin.h,skin.data));
   save('item/'+id,skin,true);
   models[id+'_body']=avatar(id,false);models[id+'_head']=avatar(id,true);
   const x=17+i*37,y=24;
   proof.copy(skin,8,8,8,8,x+4,y,2);proof.copy(skin,40,8,8,8,x+4,y,2);
   proof.copy(skin,20,20,8,12,x+4,y+16,2);
   proof.copy(skin,44,20,4,12,x-4,y+16,2);proof.copy(skin,36,52,4,12,x+20,y+16,2);
   proof.copy(skin,4,20,4,12,x+4,y+40,2);proof.copy(skin,20,52,4,12,x+12,y+40,2);
 }
 for(let i=0;i<27;i++){
  const u=(i%9)*18/16,v=Math.floor(i/9)*18/16;
  models['trash_'+i]={gui_light:'front',textures:{ui:'minetopia:item/disposal',particle:'minetopia:item/disposal'},
   elements:[{from:[0,0,7],to:[16,16,8],shade:false,faces:{south:{uv:[u,v,u+18/16,v+18/16],texture:'#ui'}}}],
   display:{gui:{scale:[1.126,1.126,1]}}};
 }
 assets['assets/minecraft/font/default.json']={providers:[{type:'bitmap',file:'minetopia:font/status.png',ascent:8,height:9,chars:['\uE580\uE581\uE582\uE583\uE584\uE585\uE586']}]};
 for(let i=0;i<7;i++)proof.copy(font,i*12,0,12,12,94+i*23,16);
 proof.copy(bin,0,0,162,54,86,39);
 const big=new Grid(proof.w*5,proof.h*5);big.copy(proof,0,0,proof.w,proof.h,0,0,5);
 fs.mkdirSync('../target',{recursive:true});
 fs.writeFileSync('../target/Minetopia-City.png',png(big.w,big.h,big.data));
 return assets;
}
