/* Mobile gestures and navigation enhancements. No business/data mutation. */
(function(){
 'use strict';
 const $=(s,r=document)=>r.querySelector(s);
 const menu=$('#moreMenu');
 const navButton=$('.nav[data-page="more"]');
 if(!menu||!navButton)return;
 const backdrop=document.createElement('div');
 backdrop.className='nf-sheet-backdrop';
 backdrop.setAttribute('aria-hidden','true');
 document.body.appendChild(backdrop);
 const indicator=document.createElement('div');
 indicator.className='nf-refresh-indicator';
 indicator.innerHTML='<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M20 7v5h-5M4 17v-5h5M5.6 9A7 7 0 0 1 18 6l2 2M4 16l2 2a7 7 0 0 0 12.4-3"/></svg> Memuat ulang ringkasan…';
 document.body.appendChild(indicator);
 function openSheet(){
  menu.classList.remove('hidden');
  requestAnimationFrame(()=>menu.classList.add('is-open'));
  backdrop.classList.add('is-open');
  navButton.setAttribute('aria-expanded','true');
  document.body.classList.add('nf-sheet-open');
 }
 function closeSheet(){
  menu.classList.remove('is-open');
  backdrop.classList.remove('is-open');
  navButton.setAttribute('aria-expanded','false');
  document.body.classList.remove('nf-sheet-open');
  window.setTimeout(()=>{if(!menu.classList.contains('is-open'))menu.classList.add('hidden')},260);
 }
 window.toggleMoreMenu=function(){menu.classList.contains('is-open')?closeSheet():openSheet()};
 window.closeMoreMenu=closeSheet;
 backdrop.addEventListener('click',closeSheet);
 document.addEventListener('keydown',e=>{if(e.key==='Escape')closeSheet()});
 let sheetStartY=0,sheetDelta=0;
 menu.addEventListener('touchstart',e=>{sheetStartY=e.touches[0].clientY;sheetDelta=0},{passive:true});
 menu.addEventListener('touchmove',e=>{sheetDelta=e.touches[0].clientY-sheetStartY},{passive:true});
 menu.addEventListener('touchend',()=>{if(sheetDelta>95)closeSheet();sheetDelta=0},{passive:true});
 // Swipe a toast away without intercepting horizontal scrolling elsewhere.
 document.addEventListener('touchstart',e=>{const t=e.target.closest('.toast');if(t)t.dataset.swipeX=e.touches[0].clientX},{passive:true});
 document.addEventListener('touchend',e=>{const t=e.target.closest('.toast');if(!t)return;const dx=e.changedTouches[0].clientX-Number(t.dataset.swipeX||0);if(Math.abs(dx)>75)t.classList.add('hidden')},{passive:true});
 // Pull-to-refresh is intentionally scoped to the dashboard and only recalculates local summaries.
 let startY=0,pulling=false,busy=false;
 document.addEventListener('touchstart',e=>{
  if(busy||!e.target.closest('#page-dashboard')||!$('#page-dashboard')||$('#page-dashboard').classList.contains('hidden')||window.scrollY>2)return;
  startY=e.touches[0].clientY;pulling=true;
 },{passive:true});
 document.addEventListener('touchmove',e=>{
  if(!pulling||busy)return;
  const dy=e.touches[0].clientY-startY;
  if(dy>0&&dy<130)indicator.style.transform='translate(-50%,'+Math.min(18,dy*.22-18)+'px)';
 },{passive:true});
 document.addEventListener('touchend',e=>{
  if(!pulling)return;pulling=false;
  const dy=e.changedTouches[0].clientY-startY;
  if(dy<78||busy)return;
  const page=$('#page-dashboard');
  if(!page||page.classList.contains('hidden'))return;
  busy=true;page.classList.add('nf-refreshing');indicator.classList.add('is-visible');
  try{if(typeof window.renderHome==='function')window.renderHome()}catch(err){console.warn('Dashboard refresh failed',err)}
  window.setTimeout(()=>{page.classList.remove('nf-refreshing');indicator.classList.remove('is-visible');indicator.style.transform='';busy=false},650);
 },{passive:true});
 // Floating primary action opens the existing cashier page; no new transaction is created.
 const fab=document.createElement('button');
 fab.type='button';fab.className='nf-fab no-print';fab.setAttribute('aria-label','Buka kasir');fab.title='Buka kasir';
 fab.innerHTML='<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M12 5v14M5 12h14"/></svg>';
 fab.addEventListener('click',()=>{if(typeof window.go==='function')window.go('pos')});
 document.body.appendChild(fab);
 // Hide the FAB on login and non-dashboard pages where it could cover form controls.
 function syncFab(){
  const login=$('#appLoginGate');
  const dashboard=$('#page-dashboard');
  const visible=dashboard&&!dashboard.classList.contains('hidden')&&(!login||window.getComputedStyle(login).display==='none');
  fab.style.display=visible?'grid':'none';
 }
 const observer=new MutationObserver(syncFab);
 document.querySelectorAll('.page,#appLoginGate').forEach(el=>observer.observe(el,{attributes:true,attributeFilter:['class','style']}));\n observer.observe(document.body,{attributes:true,attributeFilter:['class']});
 syncFab();
})();
