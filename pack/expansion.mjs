// Original inventory and street furniture meshes. Each box uses the shared pixel-art atlas.
import fs from 'node:fs';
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
   models[baton?'baton':'combat_knife']=m;
   if(!baton){
     // Black oxide blade with a bright edge, a short saw back and a brass guard.
     for(const e of m.elements.slice(-6,-4))for(const face of Object.values(e.faces))face.uv=[4.2,.2,5.8,1.8];
     for(let i=0;i<5;i++)mid('carbon',6.42,6.83+.69*i,.5,.38,.55);
     mid('brass',5.81,5.93,4.38,.22,2.1);
     m.elements.push(...take());
   }
 }
 // Red folding knife, pale cross inlay on both faces and a stepped steel tip.
 mid('carbon',6.67,1,2.66,6.86,1.27);
 mid('edge',6.58,1.23,2.84,6.44,1.32);
 for(let side of [-1,1]){
   const z=8+side*.78;
   box('race',6.73,1.28,z-.14,2.54,6.26,.28);
   box('ruby',7.09,1.05,z-.15,1.82,6.7,.3);
   box('race',7.08,1.4,z-.17,1.84,5.8,.34);
   box('snow',7.72,3.8,z-.19,.56,1.91,.38);box('snow',7.04,4.45,z-.19,1.92,.56,.38);
   for(let y of [1.71,6.54])box('silver',7.7,y,z-.2,.6,.54,.4);
 }
 mid('steel',7.05,7.77,1.86,.68,.88);
 mid('silver',7.02,8.43,1.88,4.11,.58);mid('snow',8.63,8.45,.31,4.5,.61);
 mid('edge',7.31,9.21,.38,2.02,.6);
 for(let i=0;i<4;i++)mid(i===3?'snow':'silver',7.05+.43*i,12.53+.67*i,1.89-.43*i,.68,.56);
 models.knife=mesh(take(),.89,0,.49);
 models.knife.display.gui=display([0,-20,-42],[0,0,0],.95);
 for(let side of ['lefthand','righthand']){
   models.knife.display['firstperson_'+side]=display([11,37,18],[-1.42,3.98,-3.6],.52);
   models.knife.display['thirdperson_'+side]=display([16,0,-12],[0,3,.1],.66);
   models.combat_knife.display['firstperson_'+side]=display([11,40,19],[-1.42,3.98,-3.6],.52);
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
 for(const hand of ['righthand','lefthand']){
   models.lucky_bag.display['firstperson_'+hand]=display([-1,-18,9],[1.14,3.68,-3.8],.32);
   models.lucky_bag.display['thirdperson_'+hand]=display([21,-23,-5],[0,.2,1.3],.38);
 }
 // Twin-sided candy cabinet around the existing piston. The animated strips
 // use the same chase texture as the street food machines.
 const lights=(...args)=>{
   box('gold',...args);
   for(const f of Object.values(box.last(1)[0].faces)){f.texture='#strip';f.uv=[0,0,16,16];}
 };
 box('berry',2.52,7.94,2.52,10.96,20.84,10.96);
 box('carbon',2.46,7.95,2.46,11.08,1.44,11.08);
 box('plum',2.39,8,2.39,11.22,1.29,11.22);
 box('race',2.33,26.06,2.33,11.34,2.91,11.34);
 for(const y of [9.28,26.04,28.96])box('gold',2.29,y,2.29,11.42,.24,11.42);
 for(let x of [2.26,13.43]){
   for(let z of [2.21,13.16])lights(x,9.54,z,.32,16.49,.62);
   box('pink',x,9.61,4,.32,16.36,8);
   for(let j=0;j<7;j++){
     let r=3-Math.abs(j-3);
     box('berry',x-.03,14+j,7.5-r,.38,1,1+2*r);
     if(r)box('gold',x-.1,14+j,8.5-r,.52,1,2*r-1);
   }
   for(let y of [11.24,23.41])box('mint',x-.02,y,4.01,.36,.44,7.98);
 }
 const letters=['44447','55557','74447','55655','55222'];
 for(const front of [true,false]){
   function panel(c,x,y,w,h,depth=.15,offset=0){
     box(c,front?x:16-x-w,y,front?13.5+offset:2.5-offset-depth,w,h,depth);
   }
   panel('navy',3.16,15.47,9.68,10.35,.2);
   panel('plum',3.16,9.92,9.68,5.2,.19);
   panel('gold',3.91,10.39,8.18,2.84,.32);
   panel('ink',4.14,10.64,7.72,2.36,.35);
   panel('ruby',4.14,10.6,7.72,.46,.56);
   panel('teal',4.53,13.49,4.08,1.15,.3);
   panel('mint',4.79,13.81,3.53,.55,.42);
   panel('silver',9.39,13.42,1.72,1.29,.34);
   panel('ink',10.06,13.59,.41,.92,.4);
   for(let j=0;j<3;j++){
     panel('sky',3.25,15.72+j*3.28,9.5,.22,.59);
     for(let i=0;i<3;i++){
       let x=3.96+i*2.94,y=16+j*3.28;
       let ribbon=['gold','snow','pink'][j],gift=['race','teal','blue','orange','berry','lime','mint','ruby','glow'][i+j*3];
       panel(gift,x,y,2.16,1.88,.62);
       panel(ribbon,x-.12,y+1.54,2.4,.42,.71);
       panel(ribbon,x+.85,y,.46,2.04,.74);
       for(let d of [0,1])panel(ribbon,x+.38+d*.77,y+2,.63,.45,.53);
     }
   }
   panel('berry',2.81,26.31,10.38,2.63,.24);
   letters.forEach((rows,k)=>[...rows].forEach((bits,j)=>{
     for(let i=0;i<3;i++)if(bits & (4>>i))
       panel(j===4?'gold':'snow',3.67+(k*4+i)*.46,28.19-j*.414,.461,.415,.32);
   }));
 }
 models.lucky_machine=mesh(take(),.59,-6.1,.24,153);
 models.lucky_machine.textures.strip='minetopia:item/chase';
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
     // Low payment pad, nested tilted display, receipt slot and side card reader.
     box('ink',5.04,0,4.31,5.92,.51,7.38);
     box('graphite',6.73,.46,6.12,2.54,1.01,3.76);
     box('carbon',4.68,1.29,3.08,6.64,1.4,9.84);
     box('edge',4.79,2.65,3.14,6.42,.29,9.64);
     box('graphite',4.75,2.87,3.1,6.5,.38,9.64);
     const screen=(c,x,y,w,h,d)=>{
       box(c,x,y-.26,6.43,w,h,d);
       box.last(1)[0].rotation={origin:[8,3.11,6.43],axis:'x',angle:-45};
     };
     screen('carbon',4.72,3.05,6.56,4.45,.66);
     screen('ink',5.03,3.32,5.94,3.94,.7);
     screen('ocean',5.28,3.58,5.44,3.42,.73);
     screen('mint',5.62,6.18,4.76,.39,.79);
     screen('snow',6.23,5.38,3.54,.35,.8);
     for(let i=0;i<4;i++)screen('sky',6.32+i*.92,4.32,.56,.52,.79);
     for(let i=0;i<4;i++)for(let j=0;j<4;j++)
       box(i===3?['ruby','glow','mint','lime'][j]:'silver',5.24+i*1.41,3.23,7.67+j*1.17,1.1,.26,.87);
     box('ink',5.28,1.64,12.84,5.44,.45,.2);
     box('mint',5.71,2.31,12.85,4.58,.13,.21);
     box('ink',11.29,1.69,5.31,.27,1.22,6.59);
   }
   blocks[id]=atm?mesh(take(),.69,.22,.32,29):mesh(take(),1.18,5.18,.54,29);
   for(let side of ['lefthand','righthand']){
     blocks[id].display['firstperson_'+side]=atm?display([13,30,3],[-1.72,3.05,-3.4],.315):display([18,30,3],[-1.36,5.38,-3.4],.48);
     blocks[id].display['thirdperson_'+side]=atm?display([66,32,0],[0,1.47,.5],.33):display([55,32,0],[0,3.3,1.54],.5);
   }
 }
 // Coordinates are local to the road contact, with the nose along -Z.
 function vehicle(id,body,trim){
   const heli=id==='rescue'||id==='falcon', f1=id==='formula', rescue=id==='rescue';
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
     // The supplied cabin includes its skids and engine. Finish the rotor
     // mast, tapered tail boom and lamps around the live rotor pivots.
     // Roof saddle and enclosed gearbox bridge the sloping canopy and shaft.
     b(body,0,11.02,1.97,4.55,1.81,3.98);
     b('graphite',0,12.79,1.82,3.93,.59,3.34);
     b('steel',0,13.33,1.7,2.4,.62,2.4);
     b('carbon',0,13.9,1.7,1.34,2.48,1.34);
     b('silver',0,15.72,1.7,3.55,.61,3.55);
     for(const sign of [-1,1]){
       b('graphite',sign*2.03,11.37,5.34,1.95,1.22,5.22);
       b('steel',sign*2.03,11.47,7.99,1.64,.94,.18);
       b('ink',sign*2.03,11.58,8.11,1.31,.68,.11);
       for(let i=0;i<5;i++)b('ink',sign*3.03,11.57,3.4+i*.52,.12,.76,.23);
       b('silver',sign*2.51,13.29,1.7,.32,2.74,.34);
       b('steel',sign*2.11,15.55,1.7,.99,.47,.47);
     }
     // Cantilevered boom with a two-tone stripe, fin, stabilizers and rudder.
     b(body,0,8.01,9.44,3.81,3.42,4.8);
     b(body,0,8.81,13.28,2.96,2.55,4.99);
     b(body,0,9.32,18.3,1.72,1.91,6.3);
     b(trim,0,9.66,13.22,3.04,.45,5.25);
     b(trim,0,9.66,18.62,1.79,.45,5.61);
     b(body,0,7.93,21.1,1.01,6.03,2.01);
     b(body,0,11.23,21.94,1.04,3.21,1.11);
     b(trim,0,14.4,21.97,1.1,.55,1.23);
     b('ruby',0,14.92,21.97,.75,.32,.71);
     b('graphite',0,9.44,17.92,8,.35,1.68);
     for(const sign of [-1,1]){
       b(sign>0?'mint':'ruby',sign*4,9.42,17.92,.37,.45,1.62);
       if(rescue){
         b('snow',sign*1.94,8.04,9.52,.11,3.36,3.73);
         b('ruby',sign*2.03,9.28,9.52,.14,.86,2.6);
         b('ruby',sign*2.05,8.42,9.52,.14,2.58,.86);
       }else for(let k=0;k<3;k++)b(trim,sign*1.94,8.77,9.28+k*.61,.14,1.77,.31);
     }
     b('carbon',0,3.42,-4.76,1.1,3.25,.78);
     b('graphite',0,5.46,-5.27,5.43,1.86,1.35);
     b('ink',0,5.62,-4.55,5.02,1.5,.15);
     for(let i=0;i<3;i++)b(i===1?'sky':'mint',(i-1)*1.58,5.91,-4.43,1.16,.83,.15);
     b('steel',0,4.03,-3.39,.38,1.94,.39);
     b('ink',0,5.94,-3.4,1.84,.32,.36);
   }else if(id==='atlas'||id==='summit'){
     b('leather',0,3.8,1.88,3.3,3.35,.72);
     b('carbon',0,7.14,1.88,2.4,.85,.66);
     if(id==='atlas'){
       for(let x of [-4.6,4.6])b('graphite',x,10.82,3.1,.38,.43,8.66);
       for(let z of [-.54,6.6])b('silver',0,11.22,z,9.64,.24,.47);
       b('carbon',0,11.42,3.27,8.52,.62,6.62);
       b('brass',0,11.99,3.27,8.54,.21,6.64);
       for(let z of [1.32,3.28,5.24])b('graphite',0,12.16,z,8.58,.15,.41);
     }
   }
   const base=heli?'rotor':f1?'single':['atlas','summit'].includes(id)?'touring':id;
   const donor=JSON.parse(fs.readFileSync('garage/'+base+'.json','utf8'));
   let chassis=[...(heli?shift(donor.frame,0,-3.2):donor.frame),...stock()];
   if(heli)b(trim,0,9.78,17.92,7.52,.21,1.63);
   else{
     const [y,z]=({formula:[8.35,18.35],royal:[8.6,15],gto:[7.25,12.25],charger:[6,14]})[id]||[9.66,13.12];
     for(let x of [-3.6,3.6])b('steel',x,y-.81,z,.36,1.57,.79);
     b('carbon',0,y+.61,z,12.44,.45,2.86);b(trim,0,y+.97,z,12.48,.16,2.84);
   }
   let sport=stock();
   function wheels(front){
     if(heli){
       if(front){
         for(let s of [-1,1]){
           b('silver',s*2.7,-.29,0,3.22,.53,1.46);b('silver',0,-.29,s*2.7,1.46,.53,3.22);
           b('carbon',s*9,-.17,0,17.99,.29,1.31);b('glow',s*16.72,-.21,0,.85,.39,1.32);
           b('steel',0,-.17,s*9,1.31,.3,17.99);b('glow',0,-.2,s*16.72,1.32,.38,.85);
         }
         b('edge',0,.07,0,1.6,.38,1.61);
       }else{
         b('silver',-1.21,-.31,0,.33,.62,5.5);b('ruby',-1.21,-2.75,0,.37,5.5,.62);
         b('steel',-1.56,-.52,0,2.35,1.14,1.2);
       }
     }else return (front?donor.front:donor.rear).elements;
     return stock();
   }
   const a=wheels(true),r=wheels(false);
   const all=heli?[...shift(a,16.6,1.7),...shift(r,1.55/.15,21.1)]:[...shift(a,donor.front.y,donor.front.z),...shift(r,donor.rear.y,donor.rear.z)];
   function car(elements){
      let m=mesh(elements,heli?.305:.37,heli?-2.64:f1?-1.42:-2.05,heli?.153:.182,32);
      m.textures.body='minetopia:item/garage/'+id+'_body';
      if(!heli){
        m.textures.tyre='minetopia:item/garage/'+id+'_tyre';
      }
      for(let hand of ['lefthand','righthand']){
         m.display['firstperson_'+hand]=display([2,33,1],[-1.05,heli?2.19:f1?2.87:2.48,-3.25],heli?.14:f1?.146:.174);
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
 vehicle('charger','carbon','silver');vehicle('royal','ruby','gold');vehicle('gto','race','snow');
 vehicle('falcon','navy','sky');vehicle('rescue','snow','ruby');
 // Step-through city scooters. One unit in the driven mesh is 15 cm.
 for(const [id,body,trim,seat] of [['riviera','teal','ivory','saddle'],['sprint','race','graphite','carbon']]){
   const classic=id==='riviera';
   function block(c,x,y,z,w,h,d,a=0){
     box(c,8+x-w/2,8+y-h/2,8+z-d/2,w,h,d);
     if(a)box.last(1)[0].rotation={origin:[8+x,8+y,8+z],axis:'x',angle:a};
   }
   function wheel(){
     for(let i=0;i<4;i++){
       let a=[0,22.5,45,-22.5][i];
       for(const [r,w,c] of [[1.87,1.08,'ink'],[1.33,1.14,'silver'],[1.1,1.18,'steel']]){
          block(c,0,0,0,w,2*r,.4*r,a);block(c,0,0,0,w,.4*r,2*r,a);
       }
     }
     for(const side of [-1,1]){
       for(const a of [0,45]){
          block('silver',side*.64,0,0,.13,2.38,.22,a);block('silver',side*.64,0,0,.13,.22,2.38,a);
       }
       block(trim,side*.73,0,0,.2,.7,.7,45);
     }
     return take();
   }
   const front=wheel(),rear=wheel();
   function move(v,y,z){
     let out=structuredClone(v);
     for(const e of out)for(const p of [e.from,e.to,e.rotation?.origin].filter(Boolean)){p[1]+=y;p[2]+=z;}
     return out;
   }
   block('graphite',0,1.63,-1,3.8,.47,5.75);
   for(const s of [-1,1]){
     block('silver',s*1.93,1.72,-1,.21,.23,5.68);
     block('ink',s*1.12,1.92,-1,.91,.14,3.6);
     block('steel',s*.84,3.01,-4.23,.31,2.66,.35,-22.5);
     block(body,s*.88,3.83,-3.85,.45,1.28,.6,-22.5);
     block('graphite',s*.86,2.03,3.08,.44,.51,3.8);
   }
   block(body,0,4.14,-4.86,1.92,.56,2.4);
   block(body,0,3.91,-6.14,1.89,.57,.72,45);
   block(body,0,3.48,-3.02,4.23,4.68,.7,-22.5);
   block(trim,0,3.45,-3.41,1.16,4.31,.18,-22.5);
   block(body,0,6.51,-3.64,3.91,2.09,.73,22.5);
   block('silver',0,7.64,-3.45,.68,1.34,.72,-22.5);
   block('steel',0,8.24,-3.49,5.92,.34,.52);
   block(body,0,8.26,-3.62,2.48,1.49,1.68);
   block('silver',0,8.32,-4.48,1.72,1.41,.4,classic?0:22.5);
   block('snow',0,8.32,-4.73,1.43,1.12,.19);
   block('sky',0,8.75,-2.74,1.6,.48,.26,22.5);
   for(const s of [-1,1]){
      block('ink',s*2.71,8.24,-3.43,1.19,.47,.59);
      block('silver',s*2.09,8.97,-3.54,.15,1.42,.19);
      block('graphite',s*2.09,9.78,-3.54,1.18,.79,.26);
      block('sky',s*2.09,9.78,-3.38,.98,.62,.12);
      block('glow',s*1.49,6.1,-4.16,.52,.71,.22);
   }
   block('carbon',0,3.23,1.01,2.96,2.86,2.14);
   block(body,0,4.42,2.65,3.21,1.79,6.69);
   block(trim,0,5.49,2.59,3.26,.33,6.81);
   block(seat,0,5.97,2.21,3.4,.74,6.79);block(seat,0,6.37,4.25,3.48,.33,2.7);
   for(const s of [-1,1]){
      block(body,s*1.8,3.85,3.6,1.06,2.29,4.12);
      block(body,s*1.8,3.56,1.29,1.02,2.1,1.36,-22.5);
      block(body,s*1.8,3.84,5.94,1.04,1.72,.97,22.5);
      block(trim,s*2.34,4.15,3.78,.11,.21,3.87);
      for(let j=0;j<3;j++)block('graphite',s*2.35,3.44,2.58+.47*j,.12,.65,.26,-22.5);
      block('orange',s*1.21,4.58,6.15,.62,.69,.27);
   }
   block('graphite',0,3.18,6.16,1.6,1.46,.21);
   block('gold',0,3.18,6.3,1.48,.85,.1);block('race',0,4.64,6.12,1.46,.65,.25);
   block('steel',1.45,1.63,4.66,.97,.85,4.45);block('ink',1.45,1.63,6.93,.62,.53,.27);
   if(!classic){block('carbon',0,7.31,-4.26,3.44,.5,.38);block('navy',0,9.41,-3.49,2.56,1.43,.26,-22.5);}
   const frame=take();
   block('steel',0,6.39,5.73,3.81,.32,2.29);
   block('carbon',0,7.38,5.93,3.76,1.86,2.6);
   block(body,0,8.39,5.93,3.86,.52,2.68);block('ruby',0,7.86,7.26,2.93,.38,.15);
   const kit=take();
   for(const variant of ['','_sport']){
     const f=variant?[...frame,...kit]:frame;
     models['drive_'+id+variant]=mesh(f,.69,-3.3,.27);
     models[id+variant]=mesh([...f,...move(front,1.9,-4.73),...move(rear,1.9,4.15)],.74,-3.24,.29,126);
   }
   models['axle_'+id+'_front']=mesh(front);models['axle_'+id+'_rear']=mesh(rear);
 }
 // Small embossed pharmacy bottles, color-coded by dose.
 const glyphs=[[14,17,31,17,17],[30,17,30,17,30],[15,16,16,16,15],[30,17,17,17,30],[31,16,30,16,31]];
 for(const [i,tint] of ['ruby','orange','gold','teal','berry'].entries()){
   box(tint,4,2,5,8,8,6);box(tint,5,1.5,5.5,6,.5,5);
   box('silver',5.5,10,6,5,.95,4);box('snow',5,10.95,5.5,6,1.7,5);
   for(let x=5.25;x<11;x+=.87)box('silver',x,11.02,5.39,.23,1.54,5.22);
   for(let z of [4.85,10.93]){
     box('snow',4.21,3.14,z,7.58,5.8,.22);
     for(let y=0;y<5;y++)for(let x=0;x<5;x++)if(glyphs[i][y]&(16>>x))
       box(tint,5.75+(z>8?x:4-x)*.9,7.42-y*.91,z-.04,.91,.92,.3);
   }
   models['vitamin_'+'abcde'[i]]=mesh(take(),1.08,.82,.39,18);
 }
 box('snow',1,3.5,7.72,14,9,.56);
 for(const z of [7.6,8.24]){
   for(const [i,tint] of ['ruby','orange','gold','mint','ocean','berry'].entries())
     box(tint,1.34+i*2.23,9.98,z,2.22,2.21,.16);
   for(let i=0;i<3;i++)box('steel',2,5+i*1.47,z,6+i,.52,.16);
   box('gold',11,4.76,z,2.74,2.74,.16);box('glow',11.61,5.37,z-.03,1.52,1.52,.23);
 }
 models.color_voucher=mesh(take(),1,0,.38,10);
 // City patrol and nightlife props
 mid('ink',2.2,2.1,3.8,7.3,2.8);mid('gold',2.4,2.6,3.45,5.9,3);
 for(let i=0;i<4;i++)mid('graphite',2.2,3.3+i*.93,3.8,.47,3.18);
 mid('carbon',1,8,12.7,4.2,3.65);mid('gold',1.45,8.52,10,3.42,3.9);
 mid('ink',11.52,8.44,2.58,3.3,3.93);mid('ink',6,6.2,3.4,.48,.53);
 mid('ink',9.1,6.3,.46,1.9,.51);mid('ruby',7.23,7,.55,1,.75);
 for(const y of [8.6,10.8])mid('steel',14,y,1,.62,1.8);
 for(const z of [5.92,9.95]){
   box('carbon',3,9,z,5.32,2.3,.15);

 }
 let stun=mesh(take(),.89);
 for(let side of ['lefthand','righthand']){
   stun.display['firstperson_'+side]=display([0,side==='lefthand'?-79:101,-3],[-1.8,3.6,-4.75],.53);
   stun.display['thirdperson_'+side]=display([68,side==='lefthand'?-90:90,0],[0,3.8,2.7],.52);
 }
 // Each frame has LEDs on both flanks and the rear plate facing the driver.
 for(let level=0;level<=6;level++){
   for(let i=0;i<6;i++){
     let c=i>=level?'steel':level<=2?'orange':level<=4?'glow':'mint';
     for(const z of [5.82,10.06])box(c,3.25+i*.82,9.45,z,.63,1.43,.14);
     box(c,.81,8.81+i*.46,6.61,.26,.33,2.78);
   }
   const m=structuredClone(stun);m.elements.push(...take());
   models[level===6?'taser':'taser_'+level]=m;
 }
 for(const [id,tone,b] of [['vape_mint','mint','ocean'],['vape_berry','berry','ruby']]){
   mid('carbon',5.9,1,4.2,11,3.3);mid(tone,5.74,2,4.52,8.86,3.55);
   mid(b,5.71,2,4.58,2.6,3.61);mid('steel',5.87,10.81,4.26,.57,3.61);
   mid('ink',6.6,12,2.8,1.7,2.64);mid('graphite',6.75,13.7,2.5,1.07,1.95);
   for(const z of [6.05,9.77]){
     box('carbon',7,5.24,z,2,4.7,.21);
     for(let i=0;i<3;i++)box('glow',7.47,5.67+i*.77,z-.03,1.06,.43,.27);
     box('silver',7.41,8.35,z-.04,1.18,1.1,.29);
   }
   models[id]=mesh(take(),.94,0,.32,23);
 }
 mid('snow',2,7,12,1.95,1.95);mid('brass',1,6.94,4,2.07,2.07);
 mid('gold',4.34,6.89,.45,2.17,2.17);mid('steel',13.5,6.95,1,2.05,2.05);
 mid('orange',14.52,7.1,.36,1.75,1.75);
 models.haze=mesh(take(),.94,0,.39);models.haze.display.gui=display([15,12,35],[0,0,0],1.07);
 mid('graphite',3.5,1.45,9,12.4,1);mid('silver',3.67,1.66,8.66,11.98,1.15);
 for(let x of [4.57,8.58])for(let y of [2.41,6.18,9.95]){
    mid('ocean',x,y,2.87,2.8,1.55);mid('sky',x+.31,y+.3,2.22,2.2,1.78);
    mid('snow',x+.53,y+1.24,1.82,.33,1.92);
 }
 models.flux=mesh(take(),1,0,.36,14);
 return blocks;
}
