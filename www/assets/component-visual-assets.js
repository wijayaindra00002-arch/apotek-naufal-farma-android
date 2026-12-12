/* Contextual pharmacy artwork. Decorative only; no data, actions or navigation are modified. */
(function(){
 const art={
  dashboard:"assets/realistic/illustrations/pharmacist-hero.svg",
  pos:"assets/realistic/illustrations/medicine-capsules.svg",
  price:"assets/realistic/illustrations/vitamin-bottle.svg",
  outbound:"assets/illustrations/empty-inventory.svg",
  inventory:"assets/illustrations/empty-inventory.svg",
  reports:"assets/illustrations/empty-reports.svg",
  settings:"assets/illustrations/printer-bluetooth.svg"
 };
 function decorate(root){
  (root||document).querySelectorAll(".empty:not(.has-visual-empty)").forEach(el=>{
   const page=el.closest("#page-dashboard,#page-pos,#page-price,#page-outbound,#page-inventory,#page-reports,#page-settings");
   const key=page?page.id.replace("page-",""):"dashboard";
   const img=document.createElement("img");
   img.className="empty-visual-art";img.src=art[key]||"assets/illustrations/empty-search.svg";
   img.alt="";img.setAttribute("aria-hidden","true");
   el.prepend(img);el.classList.add("has-visual-empty");
  });
  (root||document).querySelectorAll(".error-state:not(.has-visual-state),[data-visual-state='error']:not(.has-visual-state)").forEach(el=>addStateArt(el,"error"));
  (root||document).querySelectorAll(".loading-state:not(.has-visual-state),[data-visual-state='loading']:not(.has-visual-state)").forEach(el=>addStateArt(el,"loading-pharmacy"));
 }
 function addStateArt(el,name){
  const img=document.createElement("img");img.className="visual-state-art";
  img.src="assets/illustrations/"+name+".svg";img.alt="";img.setAttribute("aria-hidden","true");
  el.prepend(img);el.classList.add("has-visual-state");
 }
 function init(){
  const visualTargets=[
   "#page-dashboard .inventory-status","#page-dashboard .dash-kpi","#page-dashboard .dash-card",
   "#page-pos .cart","#page-outbound .cart","#page-inventory .inventory-tools",
   "#page-inventory .inventory-filters","#page-inventory .table-wrap",
   "#page-reports .glass","#page-settings .glass","#cameraOverlay .camera-frame",
   "#thermalPrinterStatus"
  ];
  visualTargets.forEach(selector=>document.querySelectorAll(selector).forEach(el=>el.classList.add("asset-decorated")));
  decorate(document);
  const observer=new MutationObserver(records=>records.forEach(record=>{
   record.addedNodes.forEach(node=>{if(node.nodeType===1){if(node.matches?.(".empty,.error-state,.loading-state,[data-visual-state]"))decorate(node.parentNode);decorate(node)}});
  }));
  observer.observe(document.body,{childList:true,subtree:true});
 }
 if(document.readyState==="loading")document.addEventListener("DOMContentLoaded",init,{once:true});else init();
})();