
/* ================= v1.40: 3D design (glass depth cards, 3D icons, extruded temperature, floating tab bar, tilt + light, depth background) ================= */
const D3=()=>S.d3!==false;
document.documentElement.classList.toggle('d3',D3());
/* ---- shared 3D gradients for every icon ---- */
(function(){const d=document.createElement('div');d.style.cssText='position:absolute;width:0;height:0;overflow:hidden';d.setAttribute('aria-hidden','true');d.innerHTML=`<svg width="0" height="0"><defs>
<radialGradient id="g3sun" cx="38%" cy="34%" r="70%"><stop offset="0" stop-color="#fffbe0"/><stop offset=".35" stop-color="#fde68a"/><stop offset=".75" stop-color="#fbbf24"/><stop offset="1" stop-color="#ea8a0b"/></radialGradient>
<radialGradient id="g3glow" cx="50%" cy="50%" r="50%"><stop offset="0" stop-color="#fde68a" stop-opacity=".75"/><stop offset=".55" stop-color="#fbbf24" stop-opacity=".18"/><stop offset="1" stop-color="#fbbf24" stop-opacity="0"/></radialGradient>
<linearGradient id="g3ray" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#fde68a"/><stop offset="1" stop-color="#f59e0b"/></linearGradient>
<radialGradient id="g3moon" cx="35%" cy="30%" r="75%"><stop offset="0" stop-color="#ffffff"/><stop offset=".5" stop-color="#e2e8f0"/><stop offset="1" stop-color="#94a3b8"/></radialGradient>
<radialGradient id="g3mglow" cx="50%" cy="50%" r="50%"><stop offset="0" stop-color="#e0e7ff" stop-opacity=".55"/><stop offset="1" stop-color="#e0e7ff" stop-opacity="0"/></radialGradient>
<linearGradient id="g3cl" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#ffffff"/><stop offset=".6" stop-color="#e8eef6"/><stop offset="1" stop-color="#b9c7d8"/></linearGradient>
<linearGradient id="g3cd" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#cbd5e1"/><stop offset=".6" stop-color="#94a3b8"/><stop offset="1" stop-color="#5b6b82"/></linearGradient>
<linearGradient id="g3cs" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#94a3b8"/><stop offset="1" stop-color="#334155"/></linearGradient>
<linearGradient id="g3drop" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#dbeafe"/><stop offset=".45" stop-color="#60a5fa"/><stop offset="1" stop-color="#1d4ed8"/></linearGradient>
<radialGradient id="g3snow" cx="35%" cy="35%" r="70%"><stop offset="0" stop-color="#ffffff"/><stop offset="1" stop-color="#bfdbfe"/></radialGradient>
<linearGradient id="g3bolt" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#fef9c3"/><stop offset=".5" stop-color="#facc15"/><stop offset="1" stop-color="#ea580c"/></linearGradient>
<linearGradient id="g3fog" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stop-color="#e2e8f0" stop-opacity="0"/><stop offset=".5" stop-color="#e2e8f0"/><stop offset="1" stop-color="#e2e8f0" stop-opacity="0"/></linearGradient>
<filter id="g3sh" x="-30%" y="-30%" width="160%" height="170%"><feDropShadow dx="0" dy="2.2" stdDeviation="1.8" flood-color="#0f172a" flood-opacity=".35"/></filter>
<filter id="g3soft" x="-30%" y="-30%" width="160%" height="160%"><feGaussianBlur stdDeviation=".6"/></filter></defs></svg>`;document.body.appendChild(d)})();
const sun3=(x,y,r)=>`<circle cx="${x}" cy="${y}" r="${r*1.9}" fill="url(#g3glow)"/><g class="rays3" style="transform-origin:${x}px ${y}px">${Array.from({length:8},(_,i)=>`<rect x="${x-1.4}" y="${y-r-6.5}" width="2.8" height="4.6" rx="1.4" fill="url(#g3ray)" transform="rotate(${i*45} ${x} ${y})"/>`).join('')}</g><circle cx="${x}" cy="${y}" r="${r}" fill="url(#g3sun)" filter="url(#g3sh)"/><ellipse cx="${x-r*.32}" cy="${y-r*.38}" rx="${r*.38}" ry="${r*.22}" fill="#fff" opacity=".55" filter="url(#g3soft)"/>`;
const moon3=(x,y,r)=>`<circle cx="${x}" cy="${y}" r="${r*1.7}" fill="url(#g3mglow)"/><circle cx="${x}" cy="${y}" r="${r}" fill="url(#g3moon)" filter="url(#g3sh)"/><circle cx="${x+r*.3}" cy="${y+r*.15}" r="${r*.2}" fill="#94a3b8" opacity=".45"/><circle cx="${x-r*.25}" cy="${y+r*.42}" r="${r*.13}" fill="#94a3b8" opacity=".4"/><circle cx="${x+r*.05}" cy="${y-r*.4}" r="${r*.1}" fill="#94a3b8" opacity=".35"/><ellipse cx="${x-r*.35}" cy="${y-r*.35}" rx="${r*.3}" ry="${r*.18}" fill="#fff" opacity=".6" filter="url(#g3soft)"/>`;
const cloud3=(dx,dy,s,fill)=>`<g transform="translate(${dx} ${dy}) scale(${s})" filter="url(#g3sh)"><path d="M14 50 a10 10 0 0 1 1.5-19.9 a14 14 0 0 1 26.8-4.3 a11 11 0 0 1 13.5 10.7 a7.2 7.2 0 0 1-1 14.5 z" fill="url(#${fill})"/><path d="M18 33 a11 11 0 0 1 20-6" fill="none" stroke="#fff" stroke-width="2" stroke-linecap="round" opacity=".7"/></g>`;
function icon3(code,day=1){const k=kind(code);let g='';
 if(k==='clear')g=day?sun3(32,32,13):moon3(32,31,14);
 else if(k==='partly')g=(day?sun3(23,22,10):moon3(23,21,10))+cloud3(6,8,.92,'g3cl');
 else if(k==='cloudy')g=cloud3(10,-4,.7,'g3cd')+cloud3(2,8,.95,'g3cl');
 else if(k==='fog')g=cloud3(4,-2,.9,'g3cl')+'<g stroke="url(#g3fog)" stroke-width="3.6" stroke-linecap="round"><line x1="8" y1="52" x2="46" y2="52"/><line x1="16" y1="58.5" x2="56" y2="58.5"/></g>';
 else{const dark=k==='thunder'||k==='rain';if((code===80||code===81||code===85)&&day)g+=sun3(20,17,8);g+=cloud3(3,-2,.95,dark?'g3cd':'g3cl');
  if(k==='rain'||k==='drizzle'){const n=k==='drizzle'?2:3;for(let i=0;i<n;i++){const x=22+i*10;g+=`<path class="drop" style="animation-delay:${i*.35}s" d="M${x} 51 q-3.6 5.2-3.6 7.4 a3.6 3.6 0 0 0 7.2 0 q0-2.2-3.6-7.4z" fill="url(#g3drop)"/>`}}
  if(k==='snow')for(let i=0;i<3;i++)g+=`<circle class="flake" style="animation-delay:${i*.7}s" cx="${22+i*10}" cy="${55+(i%2)*4}" r="3" fill="url(#g3snow)" filter="url(#g3sh)"/>`;
  if(k==='thunder')g+='<path class="bolt" d="M34 44l-8.5 12h6.5l-3.2 9 10.5-13h-6.6l3.6-8z" fill="url(#g3bolt)" filter="url(#g3sh)"/>'}
 return `<svg viewBox="0 0 64 64" aria-hidden="true" class="i3">${g}</svg>`}
if(D3()){icon=icon3}

/* ---- styles ---- */
{const st=document.createElement('style');st.textContent=`
html.d3 body{perspective:1400px}
html.d3 .card{background:linear-gradient(152deg,rgba(255,255,255,.22),rgba(255,255,255,.07) 42%,rgba(255,255,255,.04));border:1px solid rgba(255,255,255,.2);border-radius:24px;box-shadow:inset 0 1px 0 rgba(255,255,255,.38),inset 0 -1px 0 rgba(2,6,23,.16),0 1px 2px rgba(2,6,23,.12),0 22px 44px -18px rgba(2,6,23,.6);position:relative;transition:transform .4s cubic-bezier(.2,.8,.2,1),box-shadow .4s;will-change:transform}
html.d3 .card::after{content:"";position:absolute;inset:0;border-radius:inherit;pointer-events:none;background:radial-gradient(380px circle at var(--mx,30%) var(--my,-10%),rgba(255,255,255,.16),transparent 46%);mix-blend-mode:soft-light;opacity:.9}
html.d3 .card.tilt{box-shadow:inset 0 1px 0 rgba(255,255,255,.45),0 2px 4px rgba(2,6,23,.14),0 34px 60px -20px rgba(2,6,23,.7)}
html.d3 .card h3{color:var(--txt);opacity:.95;font-weight:700;letter-spacing:.1px;text-shadow:0 1px 0 rgba(2,6,23,.25)}
html.d3 .hero{position:relative;transform-style:preserve-3d}
html.d3 .hero .ic{width:150px;height:150px;position:relative;transform:translateZ(40px);filter:drop-shadow(0 18px 22px rgba(2,6,23,.35))}
html.d3 .hero .ic::after{content:"";position:absolute;left:22%;right:22%;bottom:-4px;height:14px;border-radius:50%;background:radial-gradient(closest-side,rgba(2,6,23,.38),transparent);animation:aw-shadow 5s ease-in-out infinite}
@keyframes aw-shadow{50%{transform:scale(.82);opacity:.6}}
html.d3 .hero .tmp{font-weight:250;letter-spacing:-3px;transform:translateZ(60px);filter:drop-shadow(0 1px 0 rgba(255,255,255,.55)) drop-shadow(0 2px 0 rgba(148,163,184,.55)) drop-shadow(0 4px 0 rgba(71,85,105,.35)) drop-shadow(0 16px 24px rgba(2,6,23,.45))}
html.d3 .i3 .rays3{animation:aw-spin 28s linear infinite}@keyframes aw-spin{to{transform:rotate(360deg)}}
html.d3 header{background:linear-gradient(to bottom,rgba(2,6,23,.28),rgba(2,6,23,0));backdrop-filter:blur(14px) saturate(1.3);-webkit-backdrop-filter:blur(14px) saturate(1.3)}
html.d3 header button,html.d3 .ibtn{border-radius:16px!important;background:linear-gradient(160deg,rgba(255,255,255,.26),rgba(255,255,255,.08))!important;box-shadow:inset 0 1px 0 rgba(255,255,255,.45),0 6px 14px -6px rgba(2,6,23,.55)!important;border:1px solid rgba(255,255,255,.2)!important}
html.d3 nav{left:12px;right:12px;bottom:calc(10px + env(safe-area-inset-bottom));border-radius:28px;padding:7px;background:linear-gradient(160deg,rgba(30,41,59,.78),rgba(15,23,42,.86));border:1px solid rgba(255,255,255,.16);box-shadow:inset 0 1px 0 rgba(255,255,255,.18),0 20px 44px -12px rgba(2,6,23,.75);backdrop-filter:blur(22px) saturate(1.4);-webkit-backdrop-filter:blur(22px) saturate(1.4)}
html.d3 nav button{transition:transform .25s cubic-bezier(.2,.8,.2,1),color .2s,background .25s;border-radius:18px}
html.d3 nav button.on{color:#0b1220!important;background:linear-gradient(165deg,#e0f2fe,#7dd3fc 55%,#38bdf8);box-shadow:inset 0 1px 0 rgba(255,255,255,.8),inset 0 -2px 0 rgba(3,105,161,.35),0 8px 16px -6px rgba(56,189,248,.7);transform:translateY(-4px)}
html.d3 nav button:active,html.d3 .chip:active,html.d3 .btn:active{transform:translateY(1px) scale(.96)}
html.d3 .chip{background:linear-gradient(165deg,rgba(255,255,255,.2),rgba(255,255,255,.06));border:1px solid rgba(255,255,255,.2);box-shadow:inset 0 1px 0 rgba(255,255,255,.3),0 4px 10px -6px rgba(2,6,23,.6)}
html.d3 .chip.on,html.d3 .seg button.on{background:linear-gradient(165deg,#e0f2fe,#7dd3fc);color:#0b1220;box-shadow:inset 0 1px 0 #fff,0 6px 14px -6px rgba(56,189,248,.8)}
html.d3 .btn{background:linear-gradient(165deg,rgba(255,255,255,.22),rgba(255,255,255,.07));box-shadow:inset 0 1px 0 rgba(255,255,255,.35),0 10px 20px -12px rgba(2,6,23,.7);border:1px solid rgba(255,255,255,.18);transition:transform .15s}
html.d3 .sw::after{box-shadow:0 2px 5px rgba(2,6,23,.45),inset 0 1px 0 #fff}
html.d3 .sw.on{box-shadow:inset 0 2px 4px rgba(2,6,23,.3),0 0 0 1px rgba(125,211,252,.4),0 0 14px rgba(125,211,252,.35)}
html.d3 .sheet .panel{border-radius:30px 30px 0 0;background:linear-gradient(180deg,rgba(30,41,59,.96),rgba(15,23,42,.98));box-shadow:inset 0 1px 0 rgba(255,255,255,.2),0 -20px 50px -10px rgba(2,6,23,.7)}
html.d3 .inp{border-radius:14px;box-shadow:inset 0 2px 5px rgba(2,6,23,.35),0 1px 0 rgba(255,255,255,.12)}
html.d3 .sk{background:linear-gradient(100deg,rgba(255,255,255,.06) 30%,rgba(255,255,255,.18) 50%,rgba(255,255,255,.06) 70%);background-size:300% 100%;animation:aw-sk 1.4s linear infinite}@keyframes aw-sk{to{background-position:-150% 0}}
html.d3[data-theme=light] nav{background:linear-gradient(160deg,rgba(255,255,255,.94),rgba(226,232,240,.9));border-color:rgba(15,23,42,.08)}html.d3[data-theme=light] .sheet .panel{background:linear-gradient(180deg,#ffffff,#f1f5f9)}html.d3[data-theme=light] .card{border-color:rgba(15,23,42,.08);box-shadow:inset 0 1px 0 #fff,0 1px 2px rgba(15,23,42,.08),0 18px 36px -18px rgba(15,23,42,.35)}html.d3[data-theme=light] .card h3{text-shadow:none}
#d3bg{position:fixed;inset:-10%;z-index:-1;pointer-events:none;overflow:hidden}
#d3bg i{position:absolute;border-radius:50%;filter:blur(60px);opacity:.55;will-change:transform;transition:transform 1.2s cubic-bezier(.2,.8,.2,1)}
#d3bg i:nth-child(1){width:60vmax;height:60vmax;left:-15%;top:-10%;background:radial-gradient(circle,color-mix(in srgb,var(--bg2) 80%,#fff),transparent 65%);animation:aw-b1 26s ease-in-out infinite}
#d3bg i:nth-child(2){width:55vmax;height:55vmax;right:-20%;top:30%;background:radial-gradient(circle,color-mix(in srgb,var(--bg1) 75%,#a78bfa),transparent 65%);animation:aw-b2 32s ease-in-out infinite}
#d3bg i:nth-child(3){width:45vmax;height:45vmax;left:10%;bottom:-20%;background:radial-gradient(circle,color-mix(in srgb,var(--bg1) 70%,#22d3ee),transparent 65%);animation:aw-b1 38s ease-in-out infinite reverse}
@keyframes aw-b1{50%{translate:6vw 5vh}}@keyframes aw-b2{50%{translate:-7vw -4vh}}
html:not(.d3) #d3bg,html.rm #d3bg i{animation:none!important}html:not(.d3) #d3bg{display:none}
html.rm.d3 .card,html.rm.d3 .hero .ic,html.rm.d3 .hero .tmp{transform:none!important}
@media (prefers-reduced-motion:reduce){html.d3 .card{transition:none}#d3bg i{animation:none}}`;document.head.appendChild(st)}
(function(){const b=document.createElement('div');b.id='d3bg';b.innerHTML='<i></i><i></i><i></i>';document.body.prepend(b)})();

/* ---- tilt + moving light: mouse over a card; phone tilt moves hero and background ---- */
(function(){const ok=()=>D3()&&!S.rm&&!matchMedia('(prefers-reduced-motion:reduce)').matches;let cur=null,raf=0,ev=null;
 const apply=()=>{raf=0;if(!ev)return;const c=ev.target.closest&&ev.target.closest('.card,.hero');if(cur&&cur!==c){cur.style.transform='';cur.classList.remove('tilt');cur=null}if(!c||!ok())return;const r=c.getBoundingClientRect(),x=(ev.clientX-r.left)/r.width,y=(ev.clientY-r.top)/r.height;
  c.style.setProperty('--mx',(x*100).toFixed(1)+'%');c.style.setProperty('--my',(y*100).toFixed(1)+'%');const big=r.height>420?.35:1;c.style.transform=`perspective(1000px) rotateX(${((.5-y)*5*big).toFixed(2)}deg) rotateY(${((x-.5)*6*big).toFixed(2)}deg) translateZ(6px)`;c.classList.add('tilt');cur=c};
 addEventListener('pointermove',e=>{if(e.pointerType!=='mouse')return;ev=e;if(!raf)raf=requestAnimationFrame(apply)},{passive:true});
 document.addEventListener('pointerleave',()=>{if(cur){cur.style.transform='';cur.classList.remove('tilt');cur=null}});
 /* touch: press-down depth on cards */
 addEventListener('pointerdown',e=>{if(e.pointerType==='mouse'||!ok())return;const c=e.target.closest('.card');if(!c)return;const r=c.getBoundingClientRect();c.style.setProperty('--mx',((e.clientX-r.left)/r.width*100)+'%');c.style.setProperty('--my',((e.clientY-r.top)/r.height*100)+'%')},{passive:true});
 /* device orientation parallax (Android gives it without a permission prompt) */
 let o=0;addEventListener('deviceorientation',e=>{if(!ok()||e.beta==null||Date.now()-o<60)return;o=Date.now();const gx=Math.max(-20,Math.min(20,e.gamma||0)),gy=Math.max(-20,Math.min(20,(e.beta||45)-45));
  $$('#d3bg i').forEach((b,i)=>{b.style.transform=`translate(${gx*(i+1)*.6}px,${gy*(i+1)*.5}px)`});const h=$('.hero .ic');if(h)h.style.transform=`translateZ(40px) translate(${gx*.5}px,${gy*.35}px) rotateY(${gx*.6}deg) rotateX(${-gy*.5}deg)`},{passive:true})})();

/* ---- setting ---- */
(function(){const r=$('#cptSw');if(!r)return;r.closest('.setl').insertAdjacentHTML('beforebegin',`<div class="setl"><span>${T('طرح سه‌بعدی نوین (عمق، نور و آیکون‌های حجمی)','Modern 3D design (depth, light, 3D icons)')}</span><button class="sw" id="d3Sw"></button></div>`);const b=$('#d3Sw');b.classList.toggle('on',D3());b.onclick=()=>{S.d3=!D3();saveS();location.reload()}})();
if(D3()&&D)setTimeout(()=>{try{renderAll()}catch(e){}},0);
