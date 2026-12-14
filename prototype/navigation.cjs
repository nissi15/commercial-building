
const {chromium}=require('playwright-core'),fs=require('fs'),path=require('path'),assert=require('assert')
;(async()=>{
 const b=await chromium.launch({executablePath:'C:/Program Files/Google/Chrome/Application/chrome.exe',headless:true})
 try{
 const p=await b.newPage({viewport:{width:393,height:798},isMobile:true,hasTouch:true})
 const issues=[]
 p.on('pageerror',e=>issues.push(e.message))
 await p.addInitScript(()=>{window.DemoAndroid={copy(){}}})
 await p.goto('data:text/html;base64,'+fs.readFileSync('../outputs/Diamond-House.html').toString('base64'))
 const test=await p.evaluate(()=>{
  const results=[]
  const bad=[]
  for(const id of Object.keys(names)){
   db=seed(); openRoute(id)
   const links=[...new Set([...document.querySelectorAll('[data-act]')].map(x=>x.dataset.act))]
   for(const link of links){
    db=seed();openRoute(id)
    const button=[...document.querySelectorAll('[data-act]')].find(x=>x.dataset.act===link)
    button.click()
    results.push(link)
    if(document.querySelector('.toast')?.innerText.includes('Open the screen gallery'))bad.push(id+' -> '+link)
   }
  }
  db=seed();openRoute('home')
  return [results.length,bad,typeof backPreview]
 })
 console.log('Buttons exercised',test,issues)
 assert.equal(issues.length,0)
 assert.equal(test[1].length,0)
 await p.locator('[data-act=pick]').tap();assert.equal(await p.evaluate(()=>route),'pick')
 assert.equal(await p.evaluate(()=>backPreview()),true)
 assert.equal(await p.evaluate(()=>route),'home')
 await p.screenshot({path:'../work/phone.png'})
 }finally{await b.close()}
})().catch(e=>{console.error(e);process.exitCode=1})
