// Kabu, the Memora mascot: a carrier pigeon in a red postal cap, with a satchel.
// One description of the shapes makes both:
//   branding/kabu/kabu_<pose>.svg                     (source art)
//   app/src/main/res/drawable/kabu_<pose>.xml         (Android vector drawables)
// Paths and simple groups only, so both come out the same. Run from the project root:
//   node branding/kabu/generate_kabu.mjs
import fs from 'node:fs';

const C={red:'#C2402F',redS:'#A83325',redD:'#8A271C',navy:'#2F4B78',ink:'#16263F',cream:'#FFF6E2',sand:'#E6D3AC',
 blush:'#EE8F78',gold:'#F0A92E',goldD:'#C97F12',green:'#2E8069',sky:'#9DB7D6',slate:'#6E8FB8',slateD:'#466A97',belly:'#D5E1EE',white:'#FFFFFF'};
const p=(d,fill,stroke,sw)=>`<path d="${d}" fill="${fill||'none'}"${stroke?` stroke="${stroke}" stroke-width="${sw}" stroke-linecap="round" stroke-linejoin="round"`:''}/>`;
const f=n=>+n.toFixed(1);
const el=(x,y,rx,ry=rx)=>`M${f(x-rx)},${f(y)}a${rx},${ry} 0 1,0 ${f(2*rx)},0a${rx},${ry} 0 1,0 ${f(-2*rx)},0Z`;
const rr=(x,y,w,h,r)=>`M${x+r},${y}h${w-2*r}q${r},0 ${r},${r}v${h-2*r}q0,${r} ${-r},${r}h${-(w-2*r)}q${-r},0 ${-r},${-r}v${-(h-2*r)}q0,${-r} ${r},${-r}Z`;
const g=(r,x,y,s)=>`<g transform="rotate(${r} ${x} ${y})">${s}</g>`;
const heart=(x,y,s)=>`M${x},${f(y+s)}C${f(x-1.7*s)},${f(y-.2*s)} ${f(x-.9*s)},${f(y-1.3*s)} ${x},${f(y-.4*s)}C${f(x+.9*s)},${f(y-1.3*s)} ${f(x+1.7*s)},${f(y-.2*s)} ${x},${f(y+s)}Z`;
// a stamp: scalloped by half-circle bites along each edge
function stamp(x,y,nx,ny,u=5){let d=`M${x},${y}`;const r=u*.32,q=(u-2*r)/2;
 for(let i=0;i<nx;i++)d+=`h${f(q)}a${f(r)},${f(r)} 0 0,0 ${f(2*r)},0h${f(q)}`;
 for(let i=0;i<ny;i++)d+=`v${f(q)}a${f(r)},${f(r)} 0 0,0 0,${f(2*r)}v${f(q)}`;
 for(let i=0;i<nx;i++)d+=`h${f(-q)}a${f(r)},${f(r)} 0 0,0 ${f(-2*r)},0h${f(-q)}`;
 for(let i=0;i<ny;i++)d+=`v${f(-q)}a${f(r)},${f(r)} 0 0,0 0,${f(-2*r)}v${f(-q)}`;return d+'Z';}
const eyes={
 open:(a,b,y,c=C.cream,dx=0)=>[a,b].map(x=>p(el(x,y,9,10.5),c)+p(el(x+dx,y+1,5.5,7),C.ink)+p(el(x+dx+2,y-2,2),C.white)).join(''),
 happy:(a,b,y,c=C.cream)=>[a,b].map(x=>p(`M${x-9},${y+4}Q${x},${y-9} ${x+9},${y+4}`,0,c,5)).join(''),
 shut:(a,b,y,c=C.cream)=>[a,b].map(x=>p(`M${x-9},${y-1}Q${x},${y+8} ${x+9},${y-1}`,0,c,5)).join(''),
 worry:(a,b,y,c=C.cream)=>p(`M${a-9},${y-15}L${a+6},${y-21}M${b+9},${y-15}L${b-6},${y-21}`,0,c,4)};
const envelope=(x,y,w,h,seal=1)=>p(rr(x,y,w,h,3),C.cream)+p(`M${x+2},${y+3}L${x+w/2},${y+h*.58}L${x+w-2},${y+3}`,0,C.sand,3)+(seal?p(heart(x+w/2,y+h*.58,5),C.red):'');
const spark=(x,y,s,c)=>p(`M${x},${y-s}Q${x},${y} ${x+s},${y}Q${x},${y} ${x},${y+s}Q${x},${y} ${x-s},${y}Q${x},${y} ${x},${y-s}Z`,c);
const confetti=()=>[[30,60,C.gold,20],[206,52,C.green,-30],[22,150,C.navy,40],[218,146,C.gold,15],[60,20,C.red,-20],[186,18,C.sky,35],[214,72,C.red,60]].map(([x,y,c,r])=>g(r,x,y,p(rr(x-4,y-6,8,12,2),c))).join('');

const WING='M166,140C186,128 204,104 210,72C218,84 220,94 218,102C226,106 226,118 220,124C224,132 216,142 206,146C198,160 182,170 168,170Z';
const SPREAD='M160,128C184,100 212,92 238,94C236,104 230,109 224,111C230,117 226,126 216,127C220,134 212,142 203,141C196,158 178,172 160,170Z';
const mir=s=>`<g transform="translate(240 0) scale(-1 1)">${s}</g>`;
function kabu(o){o=Object.assign({eye:'open',L:'down',R:'down',hat:'cap',legs:1,bag:1},o);let s=o.back||'';
 s+=p('M168,190L214,214L206,224L198,220L192,230L152,212Z',C.slateD);
 if(o.legs)s+=p('M103,222v15M137,222v15',0,C.blush,7)+p('M90,243l13,-7l13,7M103,236v8M124,243l13,-7l13,7M137,236v8',0,C.blush,6);
 else s+=p('M106,222l-6,12M134,222l6,12',0,C.blush,7);
 const w={up:WING,fly:SPREAD};if(w[o.R])s+=p(w[o.R],C.slateD);if(w[o.L])s+=mir(p(w[o.L],C.slateD));
 s+=p('M120,34C152,34 168,58 168,88C168,106 184,132 184,166C184,204 156,226 120,226C84,226 56,204 56,166C56,132 72,106 72,88C72,58 88,34 120,34Z',C.slate);
 s+=p('M120,132C146,132 160,152 160,176C160,204 142,220 120,220C98,220 80,204 80,176C80,152 94,132 120,132Z',C.belly);
 s+=p('M71,108Q120,142 169,108L174,122Q120,160 66,122Z',C.green)+p('M66,122Q120,160 174,122L177,130Q120,169 63,130Z','#7C5FA8');
 const fold=p('M60,138C42,158 38,186 50,208C66,204 80,188 82,164Z',C.slateD);
 if(o.L=='down')s+=fold;if(o.R=='down')s+=mir(fold);
 if(o.bag)s+=p('M74,126Q120,190 168,186',0,C.redD,7)+g(6,158,196,p(rr(138,180,42,32,6),C.red)+p('M138,186q0,-6 6,-6h30q6,0 6,6v8q-21,10 -42,0Z',C.redD)+p(el(159,197,3.5),C.gold));
 s+=eyes[o.eye](99,141,82,o.eye=='open'?C.cream:C.ink,o.dx||0)+(o.worry?eyes.worry(99,141,82,C.ink):'');
 s+=p(el(84,100,7,5),C.blush)+p(el(156,100,7,5),C.blush)+p('M108,94Q120,86 132,94L120,114Z',C.gold)+p('M107,95Q120,84 133,95Q120,100 107,95Z',C.cream);
 if(o.hat=='cap')s+=p('M76,54C80,30 98,20 120,20C142,20 160,30 164,54Q120,42 76,54Z',C.red)+p('M74,54Q120,38 166,54Q170,64 160,64Q120,50 80,64Q70,64 74,54Z',C.ink)+p(stamp(112,24,4,4,4),C.cream);
 if(o.hat=='party')s+=p('M92,44L120,-10L148,44Q120,54 92,44Z',C.gold)+p('M101,28L131,12M95,42L141,30',0,C.cream,5)+p(el(120,-11,7),C.red);
 if(o.letter)s+=g(-5,120,116,envelope(90,107,60,38));
 return s+(o.front||'');}
const garland=()=>{let s='';for(let i=0;i<=10;i++){const t=i/10,x=+(66+108*t).toFixed(1),y=+(118+4*52*t*(1-t)).toFixed(1);s+=p(el(x,y,8.5),i%2?C.gold:'#E8702A')+p(el(x,y,3.6),i%2?C.goldD:'#B94E14');}return s;};
const diya=p('M190,66h40q-4,14 -20,14t-20,-14Z',C.goldD)+p('M210,36q11,14 0,28q-11,-14 0,-28Z',C.gold)+p('M210,48q5,8 0,15q-5,-7 0,-15Z',C.cream);
const bell=g(14,206,56,p('M188,60C192,52 190,30 206,30C222,30 220,52 224,60Z',C.gold)+p(rr(185,58,42,7,3.5),C.goldD)+p(el(206,68,5),C.goldD));

const POSES={
hello:kabu({R:'up',back:spark(36,66,11,C.gold)}),
 ready:kabu({eye:'happy',letter:1}),
 soon:kabu({R:'up',dx:2,front:bell}),
 party:kabu({eye:'happy',L:'up',R:'up',hat:'party',back:confetti()}),
 festival:kabu({eye:'happy',bag:0,R:'up',front:garland()}),
 diwali:kabu({eye:'happy',bag:0,R:'up',front:garland()+diya}),
 sent:kabu({eye:'happy',L:'fly',R:'fly',legs:0,letter:1}),
 missed:kabu({worry:1,front:p('M184,50q-10,15 0,20q10,-5 0,-20Z',C.sky)}),
 quiet:kabu({eye:'shut',front:p('M186,44h14l-14,15h14M208,16h10l-10,11h10',0,C.sky,4.5)}),
 perch:kabu({dx:-2}),
};

// The art is drawn on 240 x 248 with 22 units of room above the cap for hats and props.
const W=240,H=270,TOP=22;
const svg=s=>`<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 ${-TOP} ${W} ${H}" width="${W}" height="${H}">\n${s.replace(/></g,'>\n<')}\n</svg>\n`;

function vector(s){
 const attr=(tag,n)=>(tag.match(new RegExp(' '+n+'="([^"]*)"'))||[])[1];
 const body=s.match(/<[^>]+>/g).map(tag=>{
  if(tag==='</g>')return '</group>';
  if(tag.startsWith('<g ')){
   const t=attr(tag,'transform'),r=t.match(/^rotate\((\S+) (\S+) (\S+)\)$/);
   if(r)return `<group android:rotation="${r[1]}" android:pivotX="${r[2]}" android:pivotY="${r[3]}">`;
   if(t===`translate(${W} 0) scale(-1 1)`)return `<group android:scaleX="-1" android:pivotX="${W/2}">`;
   throw Error('Unknown transform: '+t);
  }
  const fill=attr(tag,'fill'),stroke=attr(tag,'stroke');
  return '<path android:pathData="'+attr(tag,'d')+'"'+(fill&&fill!=='none'?` android:fillColor="${fill}"`:'')+
   (stroke?` android:strokeColor="${stroke}" android:strokeWidth="${attr(tag,'stroke-width')}" android:strokeLineCap="round" android:strokeLineJoin="round"`:'')+' />';
 }).join('\n');
 return `<?xml version="1.0" encoding="utf-8"?>
<!-- Kabu, the Memora mascot. Made by branding/kabu/generate_kabu.mjs: change the script, not this file. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="${W}dp" android:height="${H}dp"
    android:viewportWidth="${W}" android:viewportHeight="${H}">
<group android:translateY="${TOP}">
${body}
</group>
</vector>
`;
}

const DRAWABLE='app/src/main/res/drawable';
if(!fs.existsSync(DRAWABLE))throw Error('Run this from the project root.');
for(const [name,s] of Object.entries(POSES)){
 fs.writeFileSync(`branding/kabu/kabu_${name}.svg`,svg(s));
 fs.writeFileSync(`${DRAWABLE}/kabu_${name}.xml`,vector(s));
}
console.log('Wrote',Object.keys(POSES).length,'poses');
