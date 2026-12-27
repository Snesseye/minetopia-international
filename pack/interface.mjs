// Inventory glyphs are drawn into the title layer. Slot centers stay transparent.
import fs from 'node:fs';
export function interfaceArt(models,assets,png,display){
 const {themes,icons,food}=JSON.parse(fs.readFileSync('interface.json'));
 // Minecraft's chest starts at (7,17), relative to a title baseline at (8,13).
 // A glyph is 18px wide with a 1px font advance. Cover only empty menu cells.
 const providers=assets['assets/minecraft/font/default.json'].providers;
 providers.push({type:'space',advances:{'\ue600':-1,'\ue601':18,'\ue602':-162}});
 const cell=Buffer.alloc(18*18*4,Buffer.from([198,198,198,255]));
 assets['assets/minetopia/textures/font/menus/blank.png']=png(18,18,cell);
 for(let row=0;row<6;row++)providers.push({type:'bitmap',file:'minetopia:font/menus/blank.png',
   ascent:-4-18*row,height:18,chars:[String.fromCharCode(0xe610+row)]});
 // A 64-unit title glyph, centered on the sight line. Leave the bore clear
 // for the vanilla crosshair. Six radius steps give a knurled outer ring.
 const lens=Buffer.alloc(128*128*4);
 for(let y=0;y<128;y++)for(let x=0;x<128;x++){
   const a=x-63.5,b=y-63.5,r=Math.hypot(a,b),u=Math.abs(a),v=Math.abs(b);
   const dial=(Math.atan2(b,a)+Math.PI)*24/Math.PI;
   let c=null;
   if(r>=61 && r<64)c=[0,0,0,Math.round((64-r)*45)];
   if(r>=51 && r<61)c=r<53||r>59?[10,13,16,255]:
      Math.floor(dial)%2?[33,40,47,255]:[48,58,66,255];
   if(r>49 && r<51)c=[5,14,19,238];
   if(r>42 && r<49)c=[14,68,87,Math.round((r-42)*12)];
   if(r>=46 && r<51 && Math.abs(dial-Math.round(dial))<.09)c=[135,231,227,255];
   if(r<50 && r>4 && (Math.min(u,v)<1 || (r>31 && Math.min(u,v)<2)))c=[6,10,14,248];
   if(r<34 && r>5 && Math.min(u,v)<3 && Math.max(u,v)%6<1)c=[7,12,16,255];
   if(r<1)c=[255,75,47,255];
   if(c)lens.set(c,4*(128*y+x));
 }
 assets['assets/minetopia/textures/font/scope.png']=png(128,128,lens);
 providers.push({type:'bitmap',file:'minetopia:font/scope.png',height:64,ascent:29,chars:['\uE5A0']});
 const atlas=Buffer.alloc(16*16*16*4*4);
 const rgb=hex=>[...Buffer.from(hex,'hex'),255];
 const ink='101929',deep='1f3247',white='fff4df',gold='ffb733',sky='72def9',red='f24b57',lime='65eaa1',steel='859bb4';
 function paint(buf,width,x,y,w,h,col){
   const b=rgb(col);
   for(let j=y;j<y+h;j++)for(let i=x;i<x+w;i++)buf.set(b,4*(j*width+i));
 }
 let serial=0;
 function icon(name,paintIcon,flat=false){
   const pixels=Buffer.alloc(16*16*4);
   const r=(...args)=>paint(pixels,16,...args);
   const art=(color,...rows)=>{
     for(let j=0;j<rows.length;j++)for(let i=0;i<rows[j].length;i++){
       let key=rows[j][i];if(key!=='.')r(Math.floor((16-rows[j].length)/2)+i,Math.floor((16-rows.length)/2)+j,1,1,
           ({'#':color,'+':white,'-':deep,'o':gold,'*':red,'@':lime,'x':ink,'b':sky})[key]);
     }
   };
   paintIcon(r,art);
   if(!flat || name.startsWith("food_")){
     // A one-pixel silhouette and top lighting, like a small inventory sprite.
     const src=Buffer.from(pixels);
     const filled=(x,y)=>x>=0&&x<16&&y>=0&&y<16&&src[(y*16+x)*4+3]>0;
     for(let y=0;y<16;y++)for(let x=0;x<16;x++){
       const i=(y*16+x)*4;
       if(filled(x,y)){
         const light=!filled(x,y-1)?24:!filled(x,y+1)?-32:!filled(x-1,y)?10:0;
         for(let c=0;c<3;c++)pixels[i+c]=Math.max(0,Math.min(255,src[i+c]+light));
       }else if(filled(x-1,y)||filled(x+1,y)||filled(x,y-1)||filled(x,y+1))r(x,y,1,1,'30272a');
     }
   }
   for(let row=0;row<16;row++)pixels.copy(atlas,((Math.floor(serial/16)*16+row)*256+serial%16*16)*4,row*64,row*64+64);
   serial++;
   let tex='minetopia:item/interface/'+name;
   assets['assets/minetopia/textures/item/interface/'+name+'.png']=png(16,16,pixels);
   const poses={gui:display([0,0,0],[0,0,0],flat?1.18:1),ground:display([0,0,0],[0,3,0],.49),fixed:display([0,180,0],[0,0,0],1)};
   for(const hand of ['lefthand','righthand']){
     poses['firstperson_'+hand]=display([0,-24,0],[0,3,-2],.46);
     poses['thirdperson_'+hand]=display([0,0,0],[0,3,1],.48);
   }
   if(flat)for(const hand of ['lefthand','righthand']){
     poses['firstperson_'+hand]=display([0,-17,-5],[-1.95,3.8,-4.1],.54);
     poses['thirdperson_'+hand]=display([0,0,0],[0,2.4,.78],.87);
   }
   const face={uv:[0,0,16,16],texture:'#icon'};
   models[name]={gui_light:'front',textures:{particle:tex,icon:tex},display:poses,
     elements:[{from:[0,0,8],to:[16,16,flat?8:8.25],faces:{north:face,south:face}}]};
   return pixels;
 }
 const sprites={
 staff:['....#....','...###...','....#....','.#..#..#.','#########','.#..#..#.','....#....','...###...','....#....'],
 level:['...###...','..#####..','###+++###','##++o++##','##+ooo+##','###+++###','.#######.','..##.##..','.##...##.'],
 city:['...##....','...##.##.','.#.##.##.','.#.##.##.','##.##.##.','##.##.##.','##.##.###','#########'],
 bank:['....#....','..#####..','#########','.........','.#..#..#.','.#..#..#.','.#..#..#.','#########'],
 terminal:['.#######.','#+++++++#','#+++++++#','#-------#','#.#.#.#.#','#.#.#.#.#','#.#.#.@.#','.#######.'],
 garage:['..#####..','.#bbbbb#.','.#bbbbb#.','#########','#++###++#','#########','.##...##.'],
 wardrobe:['.##...##.','####.####','#########','##.###.##','..#####..','..#####..','..#####..','..#####..'],
 security:['..#####..','.##...##.','.##...##.','#########','####+####','####+####','#########','.#######.'],
 storage:['...###...','..#...#..','#########','#.......#','####o####','#.......#','#########'],
 snacks:['...ooo...','.ooooooo.','ooooooooo','.........','@@@@@@@@@','*********','.........','.ooooooo.'],
 property:['....#....','...###...','..#####..','.#######.','#########','.#.....#.','.#..##.#.','.#..##.#.','.#######.'],
 identity:['#########','#.......#','#.##.##.#','#.##....#','#....##.#','####....#','#########'],
 back:['...##...','..##....','.##.....','########','########','.##.....','..##....','...##...'],
 close:['##.....##','###...###','.###.###.','..#####..','...###...','..#####..','.###.###.','###...###','##.....##'],
 accept:['.......##','......###','.....###.','##..###..','######...','.####....','..##.....'],
 plus:['...##...','...##...','...##...','########','########','...##...','...##...','...##...'],
 minus:['########','########'],
 gear:['...###...','.#.###.#.','.#######.','###...###','###...###','###...###','.#######.','.#.###.#.','...###...'],
 up:['....#....','...###...','..#####..','.###.###.','###...###','....#....','...###...','..##.##..'],
 guide:['.##...##.','####.####','#..###..#','#..###..#','#..###..#','#..###..#','####.####','..#####..'],
 time:['..#####..','.##.#.##.','##..#..##','#...#...#','#...###.#','#.......#','##.....##','.##...##.','..#####..'],
 key:['.###.....','##.##....','#...#####','##.##.#.#','.###..#.#'],
 camera:['..###....','#######.#','##...####','##.b.####','##...####','#######.#'],
 play:['##......','####....','######..','########','######..','####....','##......'],
 pause:['###..###','###..###','###..###','###..###','###..###','###..###','###..###'],
 stop:['#######','#######','#######','#######','#######','#######','#######'],
 refresh:['..#####..','.##...##.','##...####','##....##.','.......#.','.#.....##','####...##','.##...##.','..#####..'],
 coin:['..#####..','.##.o.##.','##.ooo.##','#..o....#','#..ooo..#','#....o..#','##.ooo.##','.##.o.##.','..#####..'],
 map:['##...##..','#######.#','#..@..###','#.@@....#','#...*...#','#..bb...#','###...###','..#####.#'],
 heart:['.##...##.','####.####','#########','#########','.#######.','..#####..','...###...','....#....'],
 record:['..###..','.#####.','#######','#######','#######','.#####.','..###..'],
 image:['#########','#.....o.#','#.......#','#..#..#.#','#.###.###','#########'],
 user:['..###..','.#####.','.#####.','..###..','.......','.#####.','#######','#######'],
 card:['#########','#########','.........','#########','#oo######','#########'],
 basket:['##.......','.########','.#######.','..######.','..######.','.........','..##..##.'],
 trash:['...###...','#########','..#####..','..#.#.#..','..#.#.#..','..#.#.#..','..#####..'],
 fuel:['.####....','.#..#.#..','.#..#..#.','.####..##','.#######.','.####..#.','######...'],
 edit:['......##.','.....####','....####.','...####..','..####...','.####....','.###.....','.#.......'],
 screen:['#########','#.......#','#..bbb..#','#.......#','#########','...###...','..#####..'],
 tag:['.####....','#.####...','#######..','########.','.########','..######.','...####..','....##...'],
 folder:['####.....','#########','#.......#','#########','#########','#########'],
 on:['########','++++++++','########'],off:['--------','########','--------']
 };
 sprites.next=sprites.back.map(s=>[...s].reverse().join(''));sprites.down=sprites.up.slice().reverse();
 sprites.lock=sprites.security;sprites.case=sprites.storage;sprites.check=sprites.accept;
 const colors={
   staff:'edb83f',level:'ffbb2a',city:'7bbce2',bank:'68b759',terminal:'b779e6',garage:'e65435',
   wardrobe:'e586bc',security:'c6c8cf',storage:'bc7733',snacks:gold,property:'d97940',identity:'889bce',
   back:gold,next:gold,close:red,accept:lime,plus:lime,minus:red,gear:'bbbfc5',lock:gold,up:lime,
   guide:'ab3931',time:'f6c333',key:'f6bf41',camera:'6e777c',play:lime,pause:gold,stop:red,refresh:'53cda2',
   coin:'ffdc53',case:'be722c',map:'e4c185',heart:red,record:red,image:'976035',check:lime,user:'61bd79',
   card:'9fc644',basket:'c38343',trash:'98a69f',fuel:'e85233',edit:gold,screen:'6cbad5',tag:'f3ddae',
   folder:gold,down:'efa344',on:'5ec94f',off:'e1584e'
 };
 // Distinct silhouettes for the staff shortcuts. Leave transparent pixels
 // around every sprite so the client's native slot bevel and hover show.
 const details={
   city(r){
     for(const [x,y,w,c] of [[2,6,3,'bf7852'],[5,3,5,'719dc6'],[10,7,4,'aabdc1']]){
       r(x,y,w,14-y,c);r(x,y,w,1,'465367');
       for(let j=y+2;j<13;j+=3)for(let k=x+1;k<x+w-1;k+=2)r(k,j,1,2,j%2?'f9dc89':'e6fafc');
     }
     r(7,1,1,2,'455267');r(2,13,12,1,'52555a');
   },
   property(r){
     r(4,7,8,7,'eabf77');r(4,13,8,1,'956037');r(8,9,3,5,'70442b');
     r(5,9,2,2,sky);r(8,11,1,1,gold);r(11,3,1,4,'775142');
     for(let i=0;i<6;i++)r(7-i,2+i,2+i*2,1,i%2?'bc4730':'de6541');
   },
   garage(r){
     r(4,4,8,5,'b33224');r(5,5,6,3,'9ed5e1');r(6,5,1,2,white);
     r(2,8,12,4,'e74734');r(3,9,2,1,'ffde81');r(11,9,2,1,'ffde81');
     r(6,10,4,1,ink);r(2,11,12,1,steel);r(3,12,2,2,ink);r(11,12,2,2,ink);
   },
   user(r){
     r(5,2,6,6,'e5a56d');r(5,2,6,2,'704523');r(5,4,1,1,'704523');
     r(6,5,1,1,ink);r(9,5,1,1,ink);r(3,9,10,5,'44b48a');r(6,8,4,2,'c98259');
     r(3,11,2,3,'dd995e');r(11,11,2,3,'dd995e');
   },
   identity(r){
     r(5,4,6,5,'cb885f');r(4,2,8,3,'47599b');r(7,3,2,1,gold);r(4,5,8,1,ink);
     r(6,6,1,1,ink);r(9,6,1,1,ink);r(3,10,10,4,'586bad');r(6,9,4,2,white);
     r(7,10,2,4,'982234');r(10,11,2,1,gold);
   },
   image(r){
     r(2,3,12,10,'8b4e24');r(3,4,10,8,'8bd1ef');r(10,5,2,2,'ffe16c');
     for(let i=0;i<10;i++) {let h=5-Math.min(Math.abs(2-i),Math.abs(7-i)+1);r(i+3,12-h,1,h,i<5?'458a48':'7cbd4f');}
   },
   case(r){
     r(3,4,10,9,'ad642b');r(2,4,12,4,'e79b36');r(2,4,12,1,'ffe182');
     r(2,8,12,1,'542d18');r(7,7,2,4,'eae8d8');r(8,8,1,3,'95918a');r(3,12,10,1,'633a22');
   },
   guide(r){
     r(3,3,10,11,'973527');r(4,3,1,10,'5b2924');r(5,11,8,2,'ffe4a3');
     r(6,5,5,4,'eedda6');r(7,6,3,1,'87644c');r(9,8,2,2,red);r(7,11,2,3,'d79c24');
   },
   camera(r){
     r(2,5,9,7,'495561');r(4,3,4,2,'98a6ac');r(2,5,9,1,'b1bfc1');
     r(11,7,2,3,'242634');r(13,6,1,5,steel);r(3,7,2,2,red);r(6,7,4,4,ink);r(7,8,2,2,sky);
   },
   gear(r,art){art(colors.gear,...sprites.gear);r(6,6,3,3,'50505a');r(7,7,1,1,'f5ddaa');},
   wardrobe(r,art){art(colors.wardrobe,...sprites.wardrobe);r(5,5,5,1,'bd4c8f');r(6,6,3,1,'bd4c8f');r(6,10,3,1,'ffda7c');}
 };
 for(const key of ['on','off'])details[key]=r=>{
   r(2,5,12,6,colors[key]);r(key==='on'?9:3,6,4,4,white);
 };
 for(const key of [...themes,...icons]){
   if(!colors[key])throw Error('Missing palette for '+key);
   icon('ui_'+key,details[key]||((r,art)=>art(colors[key],...sprites[key])));
 }
 const foods={
 apple:['.....#@..','...#.@@..','.###.###.','##+######','#++######','#########','#########','.#######.','..##.##..'],
 bread:['.....ooo.','....o++oo','...oo#+oo','..oo##ooo','.oo##ooo.','oo##ooo..','o+oooo...','ooooo....','.ooo.....'],
 cookie:['..#####..','.##xx###.','#########','#xx###xx#','######xx#','###xx####','##x###x##','.#####x#.','..#####..'],
 baked_potato:['...oooo..','..o++++o.','.o+##++oo','o++##++oo','o+++++oo#','ooooooo##','########.','.#####...'],
 cooked_beef:['.....+++.','...++###+','..+#####+','.+###++#+','+##++###+','+######+.','+#####+..','.+++++...'],
 golden_carrot:['......@.@','.....@.@@','....ooo@.','...o++o.@','..o++oo..','..oooo...','.ooo.....','.oo......']};
 food.forEach((key,i)=>icon('food_'+key,(r,art)=>art([red,'b05f24','cd8037','a65f21','a7442f',gold][i],...foods[key]),true));
 fs.writeFileSync('../target/Minetopia-Icons.png',png(256,64,atlas));
}
