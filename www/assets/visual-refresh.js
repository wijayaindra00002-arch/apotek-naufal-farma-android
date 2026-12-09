/* Lightweight visual polish only: no storage, pricing, inventory, checkout or navigation logic changes. */
(function(){
 'use strict';
 const reduce=window.matchMedia&&window.matchMedia('(prefers-reduced-motion: reduce)').matches;
 function animatePage(page){
  if(reduce||!page)return;
  const nodes=page.querySelectorAll(':scope > .section-head,:scope > .visual-banner,:scope > .glass,:scope > .dash-kpi,:scope > .dash-grid > .dash-card,:scope > .inventory-status');
  nodes.forEach((node,index)=>{
   node.classList.remove('naufal-enter');
   void node.offsetWidth;
   node.style.animationDelay=Math.min(index*35,210)+'ms';
   node.classList.add('naufal-enter');
  });
 }
 document.addEventListener('click',function(event){
  const control=event.target.closest('.nav,.more-link');
  if(!control)return;
  requestAnimationFrame(function(){
   const visible=document.querySelector('.page:not(.hidden)');
   if(visible)animatePage(visible);
  });
 });
 document.addEventListener('DOMContentLoaded',function(){
  const page=document.querySelector('#page-dashboard');
  if(page)animatePage(page);
 });
})();
