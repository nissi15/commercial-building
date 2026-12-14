
const {chromium}=require('playwright-core'),fs=require('fs'),path=require('path')
const url=require('url').pathToFileURL(path.resolve('../outputs/Diamond-House.html')).href
const out='../work/screens'
fs.mkdirSync(out,{recursive:true})
;(async()=>{
 const b=await chromium.launch({executablePath:'C:/Program Files/Google/Chrome/Application/chrome.exe',headless:true,args:['--disable-gpu','--no-first-run']})
 try{
 const p=await b.newPage({viewport:{width:394,height:846},deviceScaleFactor:2})
 const issues=[]
 p.on('pageerror',e=>issues.push(e.message))
 await p.goto(url+'?proof=1')
 await p.evaluate(()=>document.fonts.ready)
 const {screens,titles}=await p.evaluate(()=>({screens:groups,titles:names}))
 const buf=[],pages=[]
 let num=0
 for(const [title,...ids] of screens){
  let group=[]
  for(const id of ids){
    const extra=await p.evaluate(id=>{openRoute(id);let m=document.querySelector('main');return m.scrollHeight-m.clientHeight},id)
    const shot=await p.screenshot({path:out+'/'+String(++num).padStart(2,'0')+' - '+titles[id]+'.png',omitBackground:true})
    group.push(`<img src="data:image/png;base64,${shot.toString('base64')}">`)
    if(extra>0)console.log(id,extra)
  }
  buf.push(group.join(''))
  pages.push(`<section><header><b>◇ &nbsp; Diamond House</b><span>${title}</span><span>${String(pages.length+1).padStart(2,'0')} / ${screens.length}</span></header><main>${group.join('')}</main><footer>${ids.map(id=>`<b>${titles[id]}</b>`).join('')}</footer></section>`)
 }
 if(issues.length)throw Error(issues)
 const doc=await b.newPage({viewport:{width:1278,height:890},deviceScaleFactor:1.35})
 const css=`@page{size:1278px 970px;margin:0}*{box-sizing:border-box}body{margin:0;background:#e3e6ed;color:#22242a;font:16px Arial}section{height:970px;break-after:page;background:radial-gradient(#f8f9fa,#e2e4eb);padding:0 24px}section:last-child{break-after:auto}header,footer,main{display:flex;align-items:center;justify-content:space-between}header{height:64px;padding:0 7px;font-size:20px;letter-spacing:-.6px}header b,header span:last-child{width:30%}header span:last-child{text-align:right;color:#686871;font-size:16px}header span:first-of-type{font-weight:bold}footer{height:60px}footer b{text-align:center;width:394px;font-weight:400;color:#50535c} img{width:394px;height:846px;border-radius:32px;box-shadow:0 12px 25px -9px #19273c2e}`
 await doc.setContent(`<style>${css}</style>${pages.join('')}`)
 await doc.evaluate(()=>Promise.all([...document.images].map(i=>i.decode())))
 await doc.pdf({path:'../outputs/Diamond-House-Screens.pdf',printBackground:true,preferCSSPageSize:true})
 await doc.setContent(`<style>${css}main{margin:22px 24px}</style><main>${buf[0]}</main>`)
 await doc.screenshot({path:'../outputs/Diamond-House-Overview.png'})
 await doc.setViewportSize({width:1278,height:Math.ceil(num/9)*305})
 await doc.setContent(`<style>body{display:grid;grid-template-columns:repeat(9,1fr);gap:6px;margin:6px;background:#aaa}img{width:100%;height:auto;box-shadow:none}</style>${buf.join('')}`)
 await doc.screenshot({path:'../work/sheet.png',scale:'css',fullPage:true})
 console.log('Exported',num)
 }finally{await b.close()}
})().catch(e=>{console.error(e);process.exitCode=1})
