/* v1.30: language. English mode = Gregorian dates, LTR, Latin digits and a runtime translator (en.json) */
(function(){var L='fa';try{L=(JSON.parse(localStorage.getItem('aw.settings')||'{}').lang)||'fa'}catch(e){}
try{var q=new URLSearchParams(location.search).get('lang');if(q==='en'||q==='fa'){L=q;var s=JSON.parse(localStorage.getItem('aw.settings')||'{}');s.lang=q;localStorage.setItem('aw.settings',JSON.stringify(s))}}catch(e){}
window.AW_LANG=L;window.awT=function(s){return s};if(L!=='en')return;
var de=document.documentElement;de.lang='en';de.dir='ltr';de.classList.add('en');
var fix=function(l){return Array.isArray(l)?l.map(fix):(typeof l==='string'&&/^fa/i.test(l))?'en-GB':l},num=function(l){l=fix(l);return l==='en-GB'?'en-US':l};
try{var D=Intl.DateTimeFormat,P=function(l,o){return new D(fix(l),o)};P.prototype=D.prototype;P.supportedLocalesOf=D.supportedLocalesOf;Intl.DateTimeFormat=P;
var NF=Intl.NumberFormat,Q=function(l,o){return new NF(num(l),o)};Q.prototype=NF.prototype;Q.supportedLocalesOf=NF.supportedLocalesOf;Intl.NumberFormat=Q;
['toLocaleString','toLocaleDateString','toLocaleTimeString'].forEach(function(f){var o=Date.prototype[f];Date.prototype[f]=function(l,p){return o.call(this,fix(l),p)}});
var nl=Number.prototype.toLocaleString;Number.prototype.toLocaleString=function(l,o){return nl.call(this,num(l),o)}}catch(e){}
var st=document.createElement('style');st.textContent='html.en:not(.trd) body{visibility:hidden}html.en body{font-family:system-ui,-apple-system,"Segoe UI",Roboto,sans-serif}html.en .r{margin-left:auto}';document.head.appendChild(st);
var M=null,RX=/[\u0600-\u06FF][\u0600-\u06FF\u200c \u060c\u061f\u061b()«»:·\/٪.!؟,\-]*[\u0600-\u06FF»)!؟.]|[\u0600-\u06FF]/g,AR=/[\u0600-\u06FF]/;
function tw(run){var lead=run.match(/^[ .:·,\-]*/)[0],rest=run.slice(lead.length),tr=rest.match(/[ .:·,\-]*$/)[0],c=rest.slice(0,rest.length-tr.length).replace(/\s+/g,' '),v=M[c];
 if(v==null){var w=c.split(' '),o=[],i=0;while(i<w.length){var j=Math.min(w.length,i+14),hit=null;for(;j>i;j--){var k=w.slice(i,j).join(' ');if(M[k]!=null){hit=M[k];break}}if(hit!=null){o.push(hit);i=j}else{o.push(w[i]);i++}}v=o.join(' ')}
 return lead+v+tr}
function T(s){if(!s||!M||!AR.test(s))return s;s=String(s).replace(RX,tw);return s.replace(/[۰-۹]/g,function(d){return d.charCodeAt(0)-1776}).replace(/[٠-٩]/g,function(d){return d.charCodeAt(0)-1632}).replace(/،/g,',').replace(/؛/g,';').replace(/؟/g,'?').replace(/[«»]/g,'"').replace(/٪/g,'%').replace(/٫/g,'.').replace(/٬/g,',').replace(/\u200c/g,'')}
var AT=['placeholder','title','aria-label','alt'];
function walk(n){if(n.nodeType===3){var v=n.nodeValue;if(AR.test(v)){var t=T(v);if(t!==v)n.nodeValue=t}return}if(n.nodeType!==1)return;var tg=n.tagName;if(tg==='SCRIPT'||tg==='STYLE'||tg==='TEXTAREA'||n.isContentEditable||n.hasAttribute('data-notr'))return;
 for(var a=0;a<AT.length;a++){var x=n.getAttribute(AT[a]);if(x&&AR.test(x))n.setAttribute(AT[a],T(x))}if(tg==='INPUT'&&(n.type==='button'||n.type==='submit')&&AR.test(n.value))n.value=T(n.value);for(var c=n.firstChild;c;c=c.nextSibling)walk(c)}
function start(){walk(document.documentElement);de.classList.add('trd');new MutationObserver(function(ms){for(var i=0;i<ms.length;i++){var m=ms[i];if(m.type==='characterData')walk(m.target);else if(m.type==='attributes')walk(m.target);else for(var k=0;k<m.addedNodes.length;k++)walk(m.addedNodes[k])}}).observe(de,{subtree:true,childList:true,characterData:true,attributes:true,attributeFilter:AT})}
window.awT=function(s){return T(s)};
['alert','confirm','prompt'].forEach(function(f){var o=window[f];window[f]=function(m,d){return o.call(window,T(m),d)}});
setTimeout(function(){de.classList.add('trd')},4000);
fetch('en.json').then(function(r){return r.json()}).then(function(j){M=j;if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',start);else start()}).catch(function(){de.classList.add('trd')});
})();
