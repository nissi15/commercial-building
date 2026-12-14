
const fs=require('fs')
const lucide=require('lucide')
const files=['core','reports','money','people','building','reminders','settings','events','app']
const scripts=files.map(f=>fs.readFileSync(f+'.js','utf8')).join('\n')
const used=new Set(scripts.match(/[A-Z][A-Za-z0-9]+/g))
const symbols={}
for(const key of used){
 let icon=lucide[key]
 if(!Array.isArray(icon)) continue
 if(icon[0]==='svg')icon=icon[2]
 symbols[key]=icon.map(([kind,attrs])=>`<${kind} ${Object.entries(attrs).map(([k,v])=>`${k}="${v}"`).join(' ')}/>`).join('')
}
const font=fs.readFileSync('node_modules/@fontsource-variable/inter/files/inter-latin-wght-normal.woff2').toString('base64')
const css=fs.readFileSync('style.css','utf8')
const notices=['lucide','@fontsource-variable/inter'].map(name=>fs.readFileSync('node_modules/'+name+'/LICENSE','utf8')).join('\n').replace(/--/g,'—')
const html=`<!doctype html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover"><meta name="theme-color" content="#f6f7fa"><title>Diamond House · Screen preview</title><style>@font-face{font-family:Inter;src:url(data:font/woff2;base64,${font});font-weight:100 900;font-display:swap}${css}</style></head><body><div id="app"></div><script>'use strict';const icons=${JSON.stringify(symbols)};${scripts}</script></body><!-- Third party notices\n${notices}\n--></html>`
fs.mkdirSync('../outputs',{recursive:true})
fs.writeFileSync('../outputs/Diamond-House.html',html)
console.log('Bundled',Object.keys(symbols).length,'icons and',html.length,'bytes')
