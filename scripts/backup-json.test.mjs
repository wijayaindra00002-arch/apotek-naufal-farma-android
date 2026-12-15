import test from 'node:test';
import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import vm from 'node:vm';

const html = await readFile(new URL('../www/index.html', import.meta.url), 'utf8');
function extractBackupFunction(source) {
  const start = source.indexOf('async function backupJSON(){');
  assert.notEqual(start, -1, 'backupJSON function must exist');
  let depth = 0, quote = null, escaped = false, begun = false;
  for (let i = start; i < source.length; i++) {
    const c = source[i];
    if (quote) {
      if (escaped) escaped = false;
      else if (c === '\\\\') escaped = true;
      else if (c === quote) quote = null;
      continue;
    }
    if (c === "'" || c === '"' || c === '`') { quote = c; continue; }
    if (c === '{') { depth++; begun = true; }
    if (c === '}' && begun && --depth === 0) return source.slice(start, i + 1);
  }
  throw new Error('Could not extract backupJSON function');
}
const fn = extractBackupFunction(html);
const payload = () => ({ app: 'Apotek Naufal Farma', format: 'naufal-farma-backup', version: 1, data: { products: [{id:'1'}], transactions: [], sales: [] } });
async function run(overrides = {}) {
  const messages = [];
  const context = {
    makeBackupPayload: payload,
    today: () => '2026-12-15',
    toBase64Utf8: value => Buffer.from(value, 'utf8').toString('base64'),
    toast: value => messages.push(value),
    TextEncoder, Blob, URL: { createObjectURL: () => 'blob:test', revokeObjectURL: () => {} },
    document: { body: { appendChild() {} }, createElement: () => ({ style: {}, click() {}, remove() {} }) },
    setTimeout: () => 1,
    window: {},
    ...overrides
  };
  const result = await vm.runInNewContext(fn + '\\nbackupJSON()', context);
  return { result, messages };
}

test('rejects an empty serialization before creating a file', async () => {
  const { result, messages } = await run({ JSON: { ...JSON, stringify: () => '' } });
  assert.equal(result, false);
  assert.match(messages.at(-1), /kosong/i);
});

test('does not report success when Android reports zero bytes', async () => {
  const { result, messages } = await run({ window: { NaufalTools: { saveBackupJson: async () => ({ saved: true, verified: true, bytes: 0 }) } } });
  assert.equal(result, false);
  assert.match(messages.at(-1), /verifikasi/i);
});

test('does not report success without native read-back verification', async () => {
  const { result, messages } = await run({ window: { NaufalTools: { saveBackupJson: async () => ({ saved: true, bytes: 500 }) } } });
  assert.equal(result, false);
  assert.match(messages.at(-1), /verifikasi/i);
});

test('accepts Android backup only when verified byte count matches payload', async () => {
  const json = JSON.stringify(payload(), null, 2);
  const bytes = Buffer.byteLength(json, 'utf8');
  const { result, messages } = await run({ window: { NaufalTools: { saveBackupJson: async () => ({ saved: true, verified: true, bytes }) } } });
  assert.equal(result, true);
  assert.match(messages.at(-1), /terverifikasi/i);
});

test('creates a non-empty Blob in browser fallback', async () => {
  const { result, messages } = await run();
  assert.equal(result, true);
  assert.match(messages.at(-1), /File backup dibuat/i);
});
