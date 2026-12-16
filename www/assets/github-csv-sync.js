(() => {
  'use strict';
  const SYNC_KEY = 'naufal_farma_github_csv_sync_v1';
  const SOURCES = [
    'https://raw.githubusercontent.com/wijayaindra00002-arch/apotek-naufal-farma-android/main/data/daftar-item.csv',
    'https://raw.githubusercontent.com/wijayaindra00002-arch/apotek-naufal-farma-android/feature/github-csv-sync-20261216/data/daftar-item.csv'
  ];
  let pendingSync = null;
  let busy = false;

  const el = id => document.getElementById(id);
  const readMeta = () => { try { return JSON.parse(localStorage.getItem(SYNC_KEY) || '{}'); } catch (_) { return {}; } };
  const writeStatus = (message, kind='info') => {
    const node = el('githubCsvSyncStatus');
    if (!node) return;
    node.textContent = message;
    node.dataset.kind = kind;
  };
  const setBusy = value => {
    busy = value;
    ['githubCsvCheckBtn','githubCsvApplyBtn'].forEach(id => { const b=el(id); if(b) b.disabled=value; });
  };
  const hashText = value => {
    let h = 2166136261;
    for (let i=0;i<value.length;i++) { h ^= value.charCodeAt(i); h = Math.imul(h,16777619); }
    return (h>>>0).toString(16).padStart(8,'0');
  };
  const money = value => {
    let s=String(value ?? '').trim();
    if (!s) return 0;
    if (s.includes('.') && /\.\d{3}(\D|$)/.test(s)) s=s.replace(/\./g,'');
    s=s.replace(',','.').replace(/[^\d.-]/g,'');
    const n=Number(s);
    if (!Number.isFinite(n)) throw new Error('Nilai angka tidak valid: '+value);
    return n;
  };
  function parseSource(text) {
    if (typeof parseCSV !== 'function') throw new Error('Parser CSV aplikasi tidak tersedia.');
    const rows = parseCSV(String(text).replace(/^\uFEFF/,''));
    const headerIndex = rows.findIndex(r => r.some(c => /nama item|nama barang|nama produk/i.test(String(c||''))));
    if (headerIndex < 0) throw new Error('Header CSV tidak ditemukan.');
    const headers = rows[headerIndex].map(x => String(x||'').trim().toLowerCase());
    const col = (...names) => headers.findIndex(x => names.includes(x));
    const ix = {
      id: col('kode item','kode','sku','id'),
      barcode: col('kode barcode','barcode','ean'),
      name: col('nama item','nama barang','nama produk','nama'),
      type: col('jenis','kategori'),
      brand: col('merek','brand'),
      stock: col('stok','stock','qty'),
      unit: col('satuan','unit'),
      buy: col('harga beli','harga_beli','purchase price'),
      sell: col('harga jual','harga_jual','selling price')
    };
    if (ix.id < 0 || ix.name < 0 || ix.stock < 0 || ix.unit < 0 || ix.buy < 0 || ix.sell < 0) throw new Error('CSV wajib memiliki kolom Kode Item, Nama Item, Stok, Satuan, Harga Beli, dan Harga Jual.');
    const seen = new Set(), incoming=[];
    for (const row of rows.slice(headerIndex+1)) {
      const name=String(row[ix.name]||'').trim();
      if (!name) continue; // Abaikan baris judul/footer tanpa nama produk.
      const id=String(row[ix.id]||'').trim();
      if (!id) throw new Error('Ditemukan produk tanpa Kode Item: '+name);
      if (seen.has(id)) throw new Error('Kode Item duplikat pada CSV: '+id);
      seen.add(id);
      const get = index => index < 0 ? '' : String(row[index] ?? '').trim();
      incoming.push({
        id, barcode:get(ix.barcode), name,
        type:get(ix.type), brand:get(ix.brand),
        stock:ix.stock<0?0:money(get(ix.stock)),
        unit:get(ix.unit), buy:ix.buy<0?0:money(get(ix.buy)),
        sell:ix.sell<0?0:money(get(ix.sell))
      });
    }
    if (!incoming.length) throw new Error('CSV tidak berisi produk yang valid.');
    return incoming;
  }
  function planMerge(incoming) {
    const local = Array.isArray(products) ? products : [];
    const byId = new Map(local.map(p => [String(p.id),p]));
    const incomingIds = new Set();
    let added=0, updated=0, unchanged=0;
    const merged = incoming.map(src => {
      incomingIds.add(String(src.id));
      const old=byId.get(String(src.id));
      if (!old) { added++; return {...src}; }
      const next={
        ...old,
        id:src.id, barcode:src.barcode, name:src.name,
        type:src.type, brand:src.brand, unit:src.unit,
        buy:src.buy, sell:src.sell,
        stock:old.stock
      };
      // CSV ini tidak menyediakan Harga BOX: pertahankan nilai lokal lama tanpa membuat nilai baru.
      if (Object.prototype.hasOwnProperty.call(old,'buyBox')) next.buyBox=old.buyBox;
      const fields=['barcode','name','type','brand','unit','buy','sell'];
      if (fields.some(k => String(old[k] ?? '') !== String(next[k] ?? ''))) updated++;
      else unchanged++;
      return next;
    });
    const localOnly=local.filter(p=>!incomingIds.has(String(p.id)));
    merged.push(...localOnly);
    return {merged,added,updated,unchanged,localOnly:localOnly.length,total:incoming.length};
  }
  function renderMeta() {
    const meta=readMeta(), label=el('githubCsvLastSync');
    if (label) label.textContent=meta.syncedAt ? 'Terakhir sinkron: '+new Date(meta.syncedAt).toLocaleString('id-ID')+' · '+Number(meta.recordCount||0).toLocaleString('id-ID')+' produk' : 'Belum pernah sinkron dari GitHub.';
  }
  async function fetchLatest() {
    if (busy) return;
    setBusy(true); pendingSync=null;
    const apply=el('githubCsvApplyBtn'); if(apply) apply.classList.add('hidden');
    writeStatus('Menghubungi GitHub dan memeriksa file CSV…');
    try {
      let response=null, usedUrl='';
      for (const url of SOURCES) {
        try {
          const r=await fetch(url+(url.includes('?')?'&':'?')+'v='+Date.now(),{cache:'no-store',headers:{'Accept':'text/csv,text/plain,*/*'}});
          if (r.ok) { response=r; usedUrl=url; break; }
        } catch (_) {}
      }
      if (!response) throw new Error('CSV belum ditemukan di GitHub. Unggah file ke data/daftar-item.csv pada repository, lalu coba lagi.');
      const text=await response.text();
      if (!text.trim()) throw new Error('File CSV GitHub kosong; sinkronisasi dibatalkan.');
      const incoming=parseSource(text);
      const hash=hashText(text);
      const plan=planMerge(incoming);
      pendingSync={...plan,hash,source:usedUrl};
      const meta=readMeta();
      const same=meta.hash===hash;
      const summary=el('githubCsvSyncSummary');
      if(summary) summary.innerHTML=
        '<div><b>'+plan.total.toLocaleString('id-ID')+'</b><span>Produk di GitHub</span></div>'+
        '<div><b>'+plan.added.toLocaleString('id-ID')+'</b><span>Produk baru</span></div>'+
        '<div><b>'+plan.updated.toLocaleString('id-ID')+'</b><span>Master diperbarui</span></div>'+
        '<div><b>'+plan.localOnly.toLocaleString('id-ID')+'</b><span>Produk lokal dipertahankan</span></div>';
      if(apply) apply.classList.remove('hidden');
      writeStatus(same ? 'CSV sama dengan sinkronisasi terakhir. Tidak ada versi baru.' : 'Preview siap. Periksa ringkasan sebelum menerapkan. Stok lokal produk lama dan seluruh transaksi tidak akan diubah.', same?'success':'info');
      renderMeta();
    } catch(e) {
      writeStatus(e.message||'Gagal memeriksa CSV GitHub.', 'error');
    } finally { setBusy(false); }
  }
  function applyLatest() {
    if (busy || !pendingSync) return;
    const before=products;
    const next=pendingSync.merged;
    const meta={hash:pendingSync.hash,source:pendingSync.source,syncedAt:new Date().toISOString(),recordCount:pendingSync.total};
    setBusy(true);
    try {
      products=next;
      if (typeof save !== 'function' || !save()) {
        products=before;
        throw new Error('Penyimpanan gagal. Data lama dipertahankan; ekspor backup lalu periksa ruang penyimpanan.');
      }
      try { localStorage.setItem(SYNC_KEY,JSON.stringify(meta)); } catch(_) {}
      if (typeof renderInventory==='function') renderInventory();
      if (typeof renderHome==='function') renderHome();
      if (typeof renderCart==='function') renderCart();
      if (typeof renderOutboundCart==='function') renderOutboundCart();
      if (typeof renderReport==='function') renderReport();
      if (typeof renderReportManage==='function') renderReportManage();
      const p=pendingSync;
      pendingSync=null;
      const apply=el('githubCsvApplyBtn'); if(apply) apply.classList.add('hidden');
      writeStatus('Sinkronisasi selesai: '+p.added+' produk baru, '+p.updated+' master diperbarui, '+p.localOnly+' produk lokal dipertahankan. Stok lokal dan transaksi tidak berubah.','success');
      const summary=el('githubCsvSyncSummary');
      if(summary) summary.innerHTML='';
      renderMeta();
      if (typeof toast==='function') toast('Sinkronisasi CSV GitHub berhasil');
    } catch(e) {
      writeStatus(e.message||'Sinkronisasi gagal. Data lokal tetap dipertahankan.','error');
    } finally { setBusy(false); }
  }
  function addStyles() {
    if (el('githubCsvSyncStyles')) return;
    const style=document.createElement('style'); style.id='githubCsvSyncStyles';
    style.textContent='#githubCsvSyncStatus{padding:11px 12px;border-radius:12px;background:var(--panel2);border:1px solid var(--line);font-size:12px;line-height:1.5;color:var(--text);margin-top:10px}#githubCsvSyncStatus[data-kind="success"]{border-color:#269b72;color:var(--green)}#githubCsvSyncStatus[data-kind="error"]{border-color:#c94b56;color:var(--red)}#githubCsvSyncSummary{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:8px;margin-top:12px}#githubCsvSyncSummary>div{padding:11px;border:1px solid var(--line);border-radius:12px;background:var(--panel2);min-width:0}#githubCsvSyncSummary b,#githubCsvSyncSummary span{display:block}#githubCsvSyncSummary b{font-size:18px;color:var(--green)}#githubCsvSyncSummary span{font-size:10px;color:var(--muted);line-height:1.4}#githubCsvApplyBtn.hidden{display:none!important}';
    document.head.appendChild(style);
  }
  window.checkGithubCsvUpdates=fetchLatest;
  window.applyGithubCsvUpdates=applyLatest;
  addStyles(); renderMeta();
})();