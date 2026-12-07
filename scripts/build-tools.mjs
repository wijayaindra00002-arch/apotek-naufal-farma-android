import { build } from 'esbuild';
await build({entryPoints:['src/mobile-tools.js'],bundle:true,format:'iife',platform:'browser',target:['es2020'],outfile:'www/mobile-tools.js',minify:true});
