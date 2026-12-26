// Inventory glyphs are drawn into the title layer. Slot centers stay transparent.
import fs from 'node:fs';
export function interfaceArt(models,assets,png,display){
 const {themes,icons,food}=JSON.parse(fs.readFileSync('interface.json'));
 const hues=['52d8d1','ffc754','7fdcff','63dfa4','d8a1ff','ff9948','ff96bc','42eadc','ddb784','ffb451','91dd70','bdacff'];
 const providers=assets['assets/minecraft/font/default.json'].providers;
 providers.push({type:'space',advances:{'\ue600':-8,'\ue601':-169}});
 const atlas=Buffer.alloc(16*16*16*6*4);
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
   for(let row=0;row<16;row++)pixels.copy(atlas,((Math.floor(serial/16)*16+row)*256+serial%16*16)*4,row*64,row*64+64);
   serial++;
   let tex='minetopia:item/interface/'+name;
   assets['assets/minetopia/textures/item/interface/'+name+'.png']=png(16,16,pixels);
   const poses={gui:display([0,0,0],[0,0,0],flat?1.5:1),ground:display([0,0,0],[0,3,0],.49),fixed:display([0,180,0],[0,0,0],1)};
   for(const hand of ['lefthand','righthand']){
     poses['firstperson_'+hand]=display([0,-24,0],[0,3,-2],.46);
     poses['thirdperson_'+hand]=display([0,0,0],[0,3,1],.48);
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
 for(const key of [...themes,...icons]){
   const accent=hues[themes.indexOf(key)]||(['close','minus','stop','trash','record','heart'].includes(key)?red:
     ['up','plus','accept','check','play','on'].includes(key)?lime:['coin','key','folder','case'].includes(key)?white:key==='off'?steel:sky);
   const sprite=icon('ui_'+key,(r,art)=>{
     r(2,1,12,14,ink);r(1,2,14,12,ink);r(2,2,12,11,deep);
     r(4,1,8,1,accent);r(5,13,6,1,accent);art(accent,...sprites[key]);
   });
   if(!themes.includes(key))continue;
   const t=themes.indexOf(key);
   for(let rows=1;rows<=6;rows++){
     const w=176,h=18*rows+17,buf=Buffer.alloc(w*h*4);
     const r=(...args)=>paint(buf,w,...args);
     r(0,0,w,17,ink);r(1,1,w-2,1,accent);r(1,2,3,15,accent);
     for(let i=0;i<4;i++)r(135+i*4,11-i,2,3+i,i===3?accent:deep);
     for(let y=0;y<16;y++)sprite.copy(buf,((y+1)*w+154)*4,y*64,y*64+64);
     for(let y=0;y<rows;y++){
       r(0,17+y*18,7,18,ink);r(169,17+y*18,7,18,ink);
       r(2,22+y*18,2,8,accent);r(172,22+y*18,2,8,accent);
       for(let x=0;x<9;x++){
         r(7+18*x,17+y*18,18,1,deep);r(7+18*x,34+y*18,18,1,ink);
         r(7+18*x,18+y*18,1,16,deep);r(24+18*x,18+y*18,1,16,ink);
       }
     }
     const file='font/menus/'+key+'_'+rows+'.png';
     assets['assets/minetopia/textures/'+file]=png(w,h,buf);
     providers.push({type:'bitmap',file:'minetopia:'+file,ascent:13,height:h,chars:[String.fromCharCode(0xe610+t*6+rows-1)]});
   }
 }
 themes.forEach((key,t)=>icon('tile_'+key,r=>{
   r(0,0,16,16,ink);r(0,0,16,1,deep);r(7,7,2,2,deep);
   r(0,15,2,1,hues[t]);r(14,0,2,1,hues[t]);
 }));
 const foods={
 apple:['.....#@..','...#.@@..','.###.###.','##+######','#++######','#########','#########','.#######.','..##.##..'],
 bread:['.....ooo.','....o++oo','...oo#+oo','..oo##ooo','.oo##ooo.','oo##ooo..','o+oooo...','ooooo....','.ooo.....'],
 cookie:['..#####..','.##xx###.','#########','#xx###xx#','######xx#','###xx####','##x###x##','.#####x#.','..#####..'],
 baked_potato:['...oooo..','..o++++o.','.o+##++oo','o++##++oo','o+++++oo#','ooooooo##','########.','.#####...'],
 cooked_beef:['.....+++.','...++###+','..+#####+','.+###++#+','+##++###+','+######+.','+#####+..','.+++++...'],
 golden_carrot:['......@.@','.....@.@@','....ooo@.','...o++o.@','..o++oo..','..oooo...','.ooo.....','.oo......']};
 food.forEach((key,i)=>icon('food_'+key,(r,art)=>art([red,'b05f24','cd8037','a65f21','a7442f',gold][i],...foods[key]),true));
 fs.writeFileSync('../target/Minetopia-Icons.png',png(256,96,atlas));
}
