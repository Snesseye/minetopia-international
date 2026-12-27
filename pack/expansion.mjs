// Original inventory and street furniture meshes. Each box uses the shared pixel-art atlas.
export function expansion(models,box,take,display){
 const palette='minetopia:item/palette';
 function mesh(elements,scale=.85,y=0,hold=.4,angle=28){
   const poses={gui:display([22,angle,0],[0,y,0],scale),fixed:display([0,180,0],[0,y,0],scale),
     ground:display([0,0,0],[0,2+y*.5,0],scale*.55)};
   for(const hand of ['lefthand','righthand']){
     poses['firstperson_'+hand]=display([9,32,-6],[-1.8,3.3+y*hold/scale,-3.3],hold);
     poses['thirdperson_'+hand]=display([69,32,0],[0,1.3,1+y*.4],hold*.92);
   }
   return {gui_light:'side',textures:{skin:palette,particle:palette},display:poses,elements};
 }
 const mid=(c,x,y,w,h,d)=>box(c,x,y,8-d/2,w,h,d);
 for(const [id,long] of [['smg',false],['marksman',true]]){
   const body=long?'denim':'graphite',accent=long?'brass':'orange';
   const length=long?23:16;
   mid('carbon',-1,8,12,2.4,2.05);mid(body,1,8.5,10,2.4,2.17);
   mid('steel',-.6,10.75,11,.33,1.92);
   mid('ink',10.4,9.3,length-11,.85,.85);mid('graphite',length-1,9.08,1.3,1.3,1.3);
   mid(body,10,8.78,long?5:3,2,1.85);
   for(let i=0;i<(long?6:3);i++)mid('ink',10.4+i*.71,9.13,.3,1.15,1.94);
   mid('carbon',2,3.6,1.72,4.7,1.65);mid('ink',1.8,3.34,2.1,.42,1.8);
   for(let j=0;j<5;j++)mid('graphite',2.03,4+j*.65,1.62,.25,1.72);
   mid('steel',4,6.35,2.2,.22,.38);mid('steel',5.96,6.5,.23,1.56,.38);mid('edge',4.77,7.2,.3,.85,.5);
   mid('ink',6.9,long?5.7:2.55,2.3,long?2.45:5.72,1.78);mid(accent,6.83,long?5.6:2.4,2.45,.42,1.84);
   mid('graphite',-5,8.2,4.05,1.6,1.8);
   mid(body,-5.7,6,long?4.7:1.55,3.98,2.1);mid('ink',-6.1,5.75,.65,4.45,2.2);
   for(let z of [6.8,9.09]){
     box(accent,1.52,9.13,z,2.4,.51,.12);box('ink',5.6,9.34,z,2.4,.72,.12);box('silver',6,9.5,z-.025,1.56,.26,.18);
   }
   for(let x=2;x<10;x+=.78)mid('steel',x,11,.44,.28,1);
   if(long){
     mid('ink',3.4,11.2,3.55,.9,1.32);mid('carbon',.2,11.88,9.2,1.4,1.42);
     for(const x of [.1,2.22,7.43,9.18])mid('steel',x,11.53,.81,2.1,2.12);
     mid('sky',-.04,11.72,.16,1.62,1.6);mid('ink',4.5,12.92,.93,.91,1.2);
   }else{mid('ink',2.3,11.2,1,1.22,1.5);mid('ink',11.9,10.67,.52,1.5,.58);mid('mint',11.9,12,.54,.24,.63);}
   let m=mesh(take(),long?.52:.66,-.3);
   m.display.gui=display([7,-12,18],[0,-.3,0],long?.52:.66);
   for(let side of ['lefthand','righthand']){
     let offset=side==='lefthand'?180:0;
     m.display['firstperson_'+side]=display([0,101-offset,offset?3:-3],[-2.2,4.05,long?-5.35:-5.5],long?.49:.5);
     m.display['thirdperson_'+side]=display([68,90-offset,0],[0,3.7,2.75],.56);
   }
   models[id]=m;
 }
 for(const [name,col] of [['compact_ammo','teal'],['heavy_ammo','ruby']]){
   const tall=col==='ruby';
   box('carbon',2,2,4,12,5,8);box(col,2.1,3,3.9,11.8,3.6,8.2);
   box('ivory',4,3.8,3.78,8,2,.14);box('ivory',4,3.8,12,8,2,.14);
   for(const z of [3.65,12.15])for(let x=5;x<11;x+=1.2)box('shadow',x,4.2,z,.49,1.16,.09);
   for(let x of [3,5.6,8.2,10.8])for(let z of [5,8.6]){
     box('brass',x,7,z,1.82,tall?4:2.7,1.82);
     box('gold',x,7.46,z,1.9,.26,1.84);
     box(tall?'copper':'silver',x+.21,tall?11:9.7,z+.21,1.4,1.3,1.4);
     box('copper',x+.51,tall?12.3:11,z+.51,.8,.61,.8);
   }
   models[name]=mesh(take(),.89,.2);
 }
 for(let baton of [false,true]){
   mid('carbon',6.97,0,2.06,5.86,1.76);
   for(let y=.4;y<5.4;y+=.77)mid('steel',6.85,y,2.3,.29,1.87);
   mid('graphite',5.84,5.5,4.32,.68,2);
   if(baton){
     mid('ink',7,6.18,2,11.56,2);mid('steel',7.23,6.21,.38,11.38,2.04);
     mid('blue',6.95,7.2,2.1,.51,2.1);mid('graphite',4.88,7.91,2.12,1.2,1.3);
     mid('carbon',4.35,7.55,1.1,4,1.24);
   }else{
     mid('edge',6.75,6.18,2.35,7.4,.78);mid('silver',7.55,6.18,1.58,7.36,.8);
     mid('snow',8.9,6.2,.28,7.37,.82);mid('silver',7.24,13.55,1.88,1.29,.65);
     mid('snow',8.07,14.84,1.05,1.05,.51);mid('brass',6.78,.1,2.44,.43,1.96);
   }
   let m=mesh(take(),.77,0,.49);
   m.display.gui=display([0,-20,-42],[0,0,0],.92);
   for(let side of ['lefthand','righthand']){
     m.display['firstperson_'+side]=display([0,75,-18],[-1.6,4,-3.6],.56);
     m.display['thirdperson_'+side]=display([18,0,-12],[0,3,.1],.68);
   }
   models[baton?'baton':'knife']=m;
 }
 // Gift tote with folded sides, stitched handles, a brass star and ribbon.
 box('wine',2.25,1.5,4,11.5,9,8);box('berry',2,2,4.22,12,7.9,7.56);
 box('plum',1.9,9.65,3.83,12.2,1.08,8.34);box('gold',2.04,9.58,3.79,11.92,.35,8.42);
 box('shadow',2.4,10.72,4.4,11.2,.13,7.2);
 for(let z of [3.74,11.92]){
   for(let x of [4.6,10.55])box('stitch',x,9.72,z,.75,4.71,.56);
   box('ivory',4.6,14.33,z,6.7,.74,.56);
   for(let i=-2;i<=2;i++){let w=([5,3,1])[Math.abs(i)];box('gold',8-w/2,5.65+i,z-.04,w,1,.39);}
 }
 for(let x of [3,6.5,9.8]){
   let c=x===3?'mint':x===6.5?'pink':'orange';
   box(c,x,10.85,5,2.76,x===6.5?3:2,5);
   box('gold',x+1,10.85,4.92,.65,x===6.5?3.1:2.1,5.18);
 }
 models.lucky_bag=mesh(take(),.82,0,.4);
 // Piston sleeve. In display space 10 2/3 units equal one block.
 box('plum',2.51,8,2.51,10.98,20.78,10.98);box('wine',2.42,8,2.42,11.16,1.54,11.16);
 box('berry',2.4,26.35,2.4,11.2,2.7,11.2);
 for(const y of [9.56,26.17,29.03])box('gold',2.38,y,2.38,11.24,.26,11.24);
 for(let z of [2.28,13.45]){
   box('navy',3.51,15.77,z,8.98,9.9,.25);
   box('ink',4.09,10.33,z,7.82,2.69,.27);
   box('steel',4,10.12,z-.05,8,.35,.37);
   box('mint',6.3,13.8,z-.05,3.4,.57,.37);
   for(let i=0;i<3;i++)for(let j=0;j<3;j++){
     let x=4.2+i*2.7,y=16.42+j*3.1;
     box(['pink','glow','teal','sky'][(i+j*3)%4],x,y,z-.19,2.14,1.94,.74);
     box('gold',x+.82,y,z-.21,.47,1.97,.78);
     box('ivory',x+.5,y+1.9,z,1.1,.44,.34);
   }
   for(let k=0;k<5;k++)box('gold',3.55+k*1.94,27.28,z-.06,1.1,.85,.39);
 }
 for(const x of [2.36,13.1])for(let z of [2.14,13.21])box('gold',x,10,z,.52,16,.52);
 models.lucky_machine=mesh(take(),.59,-6.1,.24,153);
 models.lucky_kit=structuredClone(models.lucky_machine);
 const blocks={};
 for(let atm of [true,false]){
   let id=atm?'red_sandstone_stairs':'purpur_stairs';
   if(atm){
     box('carbon',.35,0,.29,15.3,15.85,13);
     box('steel',.12,1.21,.11,15.76,14.5,12.3);
     box('silver',.1,14.73,.12,15.8,1.21,14.6);
     for(const x of [.21,14.61])box('edge',x,.26,12.21,1.18,14.67,2.41);
     box('ink',2.1,7.1,13.23,11.8,7.32,.22);
     box('ocean',3.29,7.62,13.45,9.42,6.22,.13);
     for(let i=0;i<4;i++){
       for(let x of [2.3,12.94])box('silver',x,8+i*1.39,13.45,.71,.64,.27);
       box(i===0?'mint':'sky',4,12.67-i*1.15,13.58,[6.74,4.4,3.21,5.78][i],.44,.13);
     }
     box('verdant',4,8.03,13.58,3.3,.83,.16);box('mint',8,8.03,13.58,3.7,.83,.16);
     box('graphite',1.58,4.54,12.93,12.84,1.52,2.76);
     box('silver',3.07,6.05,13.03,5.86,.24,2.91);
     box('ink',3,1.65,13.14,10,1.74,.51);box('mint',3.55,3.42,13.15,8.9,.26,.62);
     box('ink',10.33,6.14,13.16,3.5,.57,.97);box('lime',10.63,6.56,13.6,2.87,.17,.53);
     for(let i=0;i<4;i++)for(let j=0;j<3;j++)box(j===2?['ruby','gold','teal','mint'][i]:'steel',3.56+i*1.28,6.29,13.51+j*.78,.9,.13,.54);
     for(let x of [1.01,14.39])box('mint',x,2,14.61,.59,12.12,.13);
   }else{
     box('carbon',2.2,0,2.3,11.6,.93,11.4);box('steel',3,1,3,10,.51,10);box('graphite',6.58,1.45,6.2,2.84,4.7,3.6);
     box('ink',3,4.72,3.31,10,2.9,10.11);box('steel',3.4,7.6,3.41,9.2,.5,9.7);
     box('graphite',3.05,7.95,3.17,9.9,6.81,3.24);box('ink',3.53,8.31,6.4,8.94,6.1,.3);
     box('ocean',4,8.85,6.68,8,5.12,.15);
     box('mint',4.71,12.65,6.81,6.55,.59,.22);box('snow',5.26,11.17,6.8,4.63,.43,.21);
     for(let i=0;i<3;i++)box('sky',5.8+i*1.61,9.73,6.82,1,.59,.17);
     for(let i=0;i<4;i++)for(let j=0;j<4;j++)box(i===3?['ruby','glow','mint','mint'][j]:'silver',4.1+i*2,8.1,7.25+j*1.3,1.45,.48,.96);
     box('silver',4,5.34,13.35,8,1.48,.46);box('ink',4.34,5.98,13.8,7.3,.34,.19);
     box('teal',3.56,14.7,3.63,8.88,.41,2.62);
   }
   blocks[id]=mesh(take(),.69,.22,.32,29);
   for(let side of ['lefthand','righthand']){
     blocks[id].display['firstperson_'+side]=display([13,30,3],[-1.72,3.05,-3.4],.315);
     blocks[id].display['thirdperson_'+side]=display([66,32,0],[0,1.47,.5],.33);
   }
 }
 // Coordinates are local to the road contact, with the nose along -Z.
 function vehicle(id,body,trim){
   const heli=id==='rescue'||id==='falcon', f1=id==='formula', rescue=id==='rescue';
   const radius=f1?2.3:2.6, axle=f1?10.8:10.4;
   const b=(c,x,y,z,w,h,d)=>box(c,8+x-w/2,8+y,8+z-d/2,w,h,d);
   const stock=()=>take();
   const shift=(elements,y,z)=>structuredClone(elements).map(e=>{
     for(const pt of [e.from,e.to,e.rotation?.origin].filter(Boolean)){pt[1]+=y;pt[2]+=z;}
     return e;
   });
   const seat=(x,z,c)=>{
     b(c,x,2.52,z,3.8,.78,3.9);b('carbon',x,3.25,z+2,3.94,3.18,.61);
     b(c,x,3.55,z+1.62,3.29,2.55,.28);b(c,x,6.41,z+2,2.2,1.15,.62);
   };
   const dash=(y)=>{
     b('ink',0,y,-4.09,3,.28,.27);b('graphite',0,y-1.95,-4.09,3,.32,.27);
     for(const x of [-1.46,1.46])b('carbon',x,y-1.83,-4.09,.32,1.9,.27);
     b('steel',0,y-1.22,-4.07,2.7,.45,.21);b(trim,0,y-1.34,-3.9,.7,.71,.22);
     for(let i=0;i<5;i++)b(i===4?'ruby':'mint',-1+i*.5,y-.23,-5.1,.28,.28,.2);
   };
   if(heli){
     b('carbon',0,1.21,.09,10.6,2.06,15);
     b(body,0,2.51,-3.6,11.8,2.5,12.6);
     b(body,0,3.2,-10,10.8,2.4,2.8);
     b(trim,0,3.69,-11.92,8.65,1.46,1.28);
     b('graphite',0,4.78,-10.07,10.7,1.73,2.01);
     b(body,0,4.3,4,11.68,8.7,6.3);
     b(body,0,12.8,-1.76,11.38,.98,13.43);
     b(trim,0,13.78,-.75,9.12,.52,10.92);
     b('steel',0,14.23,0,2,2.1,2);b('carbon',0,15.46,0,3.65,.83,3.65);
     for(const sign of [-1,1]){
       let x=5.56*sign;
       b('graphite',x,0,.7,.61,.52,18);
       for(let z of [-5,5])b('steel',sign*4.85,.3,z,1.63,1.9,.55);
       b(body,x,4.1,-3.77,.57,1.78,11);
       b(trim,x,5.86,-3.77,.62,.34,11);
       for(let z of [-8.81,.9])b(body,x,5.81,z,.48,7.16,.65);
       b('carbon',x,6.1,-8.29,.35,6.95,.36);
       b('snow',sign*3.4,4.1,-12.59,1.19,.55,.34);
       b('graphite',sign*3.3,12.83,6.22,2.44,1.3,4.14);
       b('ink',sign*3.3,13.04,8.31,1.74,.94,.18);
       for(let i=0;i<5;i++)b('carbon',sign*5.91,11,2.66+i*.73,.14,1.27,.41);
       if(rescue){
         b('ruby',sign*5.96,7.3,4.27,.18,1.06,4.14);
         b('ruby',sign*5.96,5.8,4.27,.18,4,1.19);
       }else for(let k=0;k<3;k++)b(trim,sign*5.96,6.72+k*.57,4.16,.14,.33,3-k*.5);
     }
     b(body,0,7.88,11.22,3.05,2.91,9.66);b(trim,0,9.67,12,3.12,.51,8.22);
     b(body,0,7.36,16.45,1.07,7,2.93);b(trim,0,14.26,16.45,1.11,.8,2.93);
     b('ruby',0,15.06,16.3,.77,.37,.79);b('graphite',0,8.41,13.46,8,.45,1.55);
     b('steel',0,4.87,-6,8.89,1.4,1.87);dash(7.44);
     b('leather',0,4.97,1.33,4.7,1.2,1.26);
   }else if(f1){
     b('carbon',0,.8,0,6.34,.62,25);b(body,0,1.41,0,4.9,1.23,23.24);
     b(body,0,2.64,-8,3.82,1.73,7.34);b(body,0,2.17,-13,2.19,1.38,6.35);
     b(trim,0,3.55,-13,.69,.15,6.35);b('carbon',0,.78,-15.31,12.6,.38,3.05);
     b(trim,0,1.25,-14.53,11.78,.41,1.21);
     b('carbon',0,2.57,6,4.1,2.6,6.47);b(body,0,5,5.8,3.48,1.95,5.52);
     b('ink',0,6.1,2.88,1.96,.68,.33);
     for(let sign of [-1,1]){
       b(body,sign*3.29,1.33,.4,2.33,2.84,12.63);
       b('ink',sign*3.46,1.8,-5.96,1.73,1.7,.41);
       b(trim,sign*4.51,2.26,.5,.16,.71,10.31);
       for(let i=0;i<3;i++)b('snow',sign*4.57,3.25,i*1.12,.15,.65,.59);
       b('graphite',sign*5.94,1.05,-15.43,.44,1.18,3);
       b(body,sign*5.21,4.59,13.91,.56,2.51,3.74);
       b('steel',sign*1.46,2.4,12.32,.42,3.88,2.43);
       b('carbon',sign*2.9,4.15,-3.31,.41,1.31,.44);
       b(body,sign*3.35,5.32,-3.31,1.46,.65,.67);
       for(let z of [-axle,axle])b('graphite',sign*3.3,1.73,z,3.47,.38,.53);
     }
     b('carbon',0,5.46,13.76,10.4,.51,3.1);b(body,0,6.39,14.32,10.31,.48,1.92);
     b('ruby',0,2.28,12.47,1.18,.89,.31);
     b('graphite',0,2.6,2.7,4.4,3.84,.85);dash(5.22);
   }else{
     b('ink',0,1.53,0,10.14,1.07,30.24);
     b(body,0,2.41,0,14.32,.68,14.7);
     b(body,0,5.31,-11,14.36,1.57,8.81);
     b(body,0,5.31,13.43,14.36,1.57,4);
     for(const side of [-1,1]){
       b(body,side*6.8,2.41,0,.79,4.47,14.7);
       b(body,side*6.8,5.31,2,.81,1.57,19.5);
       b('graphite',side*6.3,4,1,.26,2.74,16);
     }
     b(body,0,2.33,-14.47,14.35,3.38,2.27);b(body,0,2.28,14.43,14.33,3.39,2.41);
     b('carbon',0,1.64,-15.26,14.67,1.37,1.18);b('carbon',0,1.66,15.24,14.67,1.31,1.21);
     b('ink',0,3.55,-15.69,7.15,2.63,.37);
     for(let i=0;i<8;i++)b('steel',-3.1+i*.879,3.73,-15.92,.34,2.25,.25);
     b('silver',0,4.26,-16.08,1.6,1.05,.17);
     for(let z of [-15.91,15.91]){b('ivory',0,2.43,z,3.1,.92,.16);b('blue',-1.2,2.4,z,.51,.96,.2);}
     b('graphite',0,6.87,10.8,13.08,.41,2.66);
     b(body,0,12.23,2.56,13.6,.83,19.69);b(trim,0,13,2.34,12.13,.45,17.92);
     b(body,0,6.7,13.89,14.31,1.26,3.4);
     b('graphite',0,6.9,-6.5,12.84,.66,1.38);
     for(let sign of [-1,1]){
       let x=sign*7.14;
       for(let z of [-10.4,10.4]){
         b('carbon',x,5.16,z,.92,.59,6.34);
         for(let side of [-1,1])b('graphite',x,2.05,z+side*2.98,.83,3.4,.58);
       }
       b('carbon',x,1.56,0,.73,.68,14.97);
       b(trim,x,3.34,.1,.36,.33,13.9);
       b(body,x,6.81,2.82,.38,.9,19.71);
       b('ink',x,7.71,2.82,.44,.28,19.17);
       for(let z of [-6.19,3.33,11.76]){
         b(body,sign*6.67,7.53,z,.67,4.78,.86);
         b('graphite',x,3.4,z,.29,4.17,.14);
       }
       for(let z of [1.73,9.91])b('silver',sign*7.43,6.63,z,.36,.36,1.45);
       b('carbon',sign*7.5,7.89,-5.73,1.31,1.06,1.36);
       b('silver',sign*7.5,8.07,-5,1.07,.72,.15);
       b('ink',sign*5.29,4.64,-15.69,3.58,1.49,.34);
       b('snow',sign*5.09,5.09,-15.94,2.68,.78,.26);b('glow',sign*6.74,4.7,-15.94,.39,1.28,.25);
       b('ruby',sign*5.68,4.7,15.72,2.89,1.64,.52);
       b('snow',sign*5.68,5.28,16,2.4,.27,.12);
       b('steel',sign*4.8,1.41,15.77,.97,.88,1.18);
       b('ink',sign*4.8,1.52,16.39,.72,.56,.14);
       b('steel',sign*4.92,13.44,2.61,.38,.43,15.61);
       if(id==='atlas' && sign===1)for(let z of [-2,3,8])b('graphite',0,13.8,z,10.52,.25,.49);
       if(id==='summit')b('snow',sign*4,6.85,-10.9,.65,.13,7.7);
     }
     // Hollow window band. The dashboard and benches surround the centered driver.
     seat(0,0,'leather');for(let x of [-4.54,0,4.54])seat(x,6.86,'leather');
     dash(8.06);
   }
   let chassis=stock();
   if(heli)b(trim,0,11.55,13.88,7.52,.57,1.83);
   else{let y=f1?7.53:12.95,z=f1?14:11.63;for(let x of [-3.6,3.6])b('steel',x,y-.81,z,.36,1.57,.79);b('carbon',0,y+.61,z,12.44,.45,2.86);b(trim,0,y+.97,z,12.48,.16,2.84);}
   let sport=stock();
   function wheels(front){
     if(heli){
       if(front){
         for(let s of [-1,1]){
           b('carbon',s*9,-.17,0,17.99,.29,1.31);b('glow',s*16.72,-.21,0,.85,.39,1.32);
           b('steel',0,-.17,s*9,1.31,.3,17.99);b('glow',0,-.2,s*16.72,1.32,.38,.85);
         }
         b('edge',0,.07,0,1.6,.38,1.61);
       }else{
         b('silver',-1.21,0,0,1.39,.64,6.74);b('ruby',-1.22,-3.31,0,1.31,6.65,.65);
         b('steel',-1.56,-.52,0,2.35,1.14,1.2);
       }
     }else for(let s of [-1,1]){
       let x=(f1?5.15:6.16)*s,r=radius,w=f1?2.71:2.44;
       for(let angle of [0,45]){
         for(let [c,f,q] of [['ink',1,w],['carbon',.88,w+.08],[trim,.7,w+.13],['graphite',.58,w+.21]]){
           b(c,x,-r*f,0,q,2*r*f,.83*r*f);
           b(c,x,-.415*r*f,0,q,.83*r*f,2*r*f);
           if(angle)for(let e of box.last(2))e.rotation={axis:'x',angle,origin:[8,8,8]};
         }
       }
       b('silver',x,-.21,0,w+.28,.42,r);b('silver',x,-r*.52,0,w+.28,r*1.04,.42);
       b('edge',x,-.51,0,w+.37,1.02,1);b(trim,x,-.29,0,w+.41,.58,.58);
     }
     return stock();
   }
   const a=wheels(true),r=wheels(false);
   const all=heli?[...shift(a,16.6,0),...shift(r,1.55/.15,2.48/.15)]:[...shift(a,radius,-axle),...shift(r,radius,axle)];
   function car(elements){
      let m=mesh(elements,heli?.305:.37,heli?-2.64:f1?-1.42:-2.57,heli?.153:.182,32);
      for(let hand of ['lefthand','righthand']){
         m.display['firstperson_'+hand]=display([9,37,5],[-1.54,heli?1.77:f1?2.55:2.07,-3.6],heli?.144:.168);
         m.display['thirdperson_'+hand]=display([72,55,0],[0,1.1,.82],heli?.13:.158);
      }
      return m;
   }
   for(let suffix of ['','_sport']){
     let frame=suffix?[...chassis,...sport]:chassis;
     models[id+suffix]=car([...frame,...all]);
     models['drive_'+id+suffix]=car(frame);
   }
   models['axle_'+id+'_front']=car(a);models['axle_'+id+'_rear']=car(r);
 }
 vehicle('atlas','forest','brass');vehicle('summit','ocean','silver');vehicle('formula','race','gold');
 vehicle('falcon','navy','sky');vehicle('rescue','snow','ruby');
 return blocks;
}
