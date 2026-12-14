
const {chromium}=require('playwright-core'),path=require('path'),fs=require('fs'),assert=require('assert')
const url=require('url').pathToFileURL(path.resolve('../outputs/Diamond-House.html')).href
;(async()=>{
 const b=await chromium.launch({executablePath:'C:/Program Files/Google/Chrome/Application/chrome.exe',headless:true,args:['--disable-gpu','--no-first-run']})
 try{
 const p=await b.newPage({viewport:{width:1280,height:980}})
 const issues=[]
 p.on('pageerror',e=>{console.log(e.message);issues.push(e.message)})
 await p.goto(url);await p.evaluate(()=>document.fonts.ready)
 await p.screenshot({path:'../work/gallery.png'})
 console.log(await p.evaluate(()=>[document.querySelectorAll('.frame').length,typeof groups,document.querySelectorAll('.view')[0]?.scrollHeight]))
 if(issues.length)throw Error(issues)
 const ids=await p.evaluate(()=>Object.keys(names))
 for(const width of [394,360]){
 await p.setViewportSize({width,height:width===394?846:780})
 await p.goto(url+'?proof=1')
 await p.evaluate(()=>document.fonts.ready)
 if(width===360)await p.evaluate(()=>document.body.classList.remove('proof'))
 for(const id of ids){
  const data=await p.evaluate(id=>{
    openRoute(id)
    const out=[...document.querySelectorAll('.view,.row,.card,.primary,.filters,.summary,.pill,.tab,.inline,.money,.trio,.stack,.field,.tag,.pair')].filter(e=>e.clientWidth>0&&e.scrollWidth-e.clientWidth>3).map(e=>[e.className,e.scrollWidth-e.clientWidth,e.innerText.substring(0,25)])
    const main=document.querySelector('.view')
    return {out,scroll:main.scrollHeight-main.clientHeight,missing:[...document.querySelectorAll('svg')].filter(e=>e.children.length===0).length}
  },id)
  if(data.out.length||data.missing||id==='home'||id==='pay'||id==='tenant')console.log(width,id,JSON.stringify(data))
  if(width===394&&['home','tenant','pay','reminders','preview'].includes(id))await p.screenshot({path:`../work/${id}.png`})
 }
 }
 console.log('Checked',ids.length,'views at two widths')
 await p.goto(url)
 p.setDefaultTimeout(3000)
 const act=async id=>p.locator(`[data-act="${id}"]`).first().click()
 const value=fn=>p.evaluate(fn)
 const open=id=>p.evaluate(id=>openRoute(id),id)
 const field=(name,val)=>p.locator(`[name="${name}"]`).fill(val)
 await act('pick');await act('pay:0');await field('n','100000');await act('savePay')
 assert.equal(await value(()=>due(person(0))),50000)
 assert.equal(await value(()=>unpaid()),2000000)
 await act('receipt:46');await act('reverse');await act('doReverse')
 assert.equal(await value(()=>unpaid()),2100000)
 await open('pay');await field('n','400000');await act('savePay');assert.equal(await value(()=>credit(person(0))),250000)
 await open('home');await act('reminders');await act('select:1');await act('select:2');await act('template');await act('preview')
 assert.match(await p.locator('.message').innerText(),/Nova Print.*250,000/)
 await act('composer');await act('next');assert.match(await p.locator('.message').innerText(),/Vista Lab.*300,000/)
 await act('next');assert.equal(await value(()=>route),'finished')
 await open('job');await field('cost','18000');await act('closeJob');assert.equal(await value(()=>total(db.expenses)),638000)
 await open('adjust');await field('discount','20000');await field('reason','Demo');await act('saveAdjust')
 assert.equal(await value(()=>person(0).adj),-20000)
 await open('history');await act('audit:0');await act('undo');assert.equal(await value(()=>person(0).adj),0)
 await open('sync');await act('toggleOffline');await open('pay');await act('savePay');assert.equal(await value(()=>db.queue),1)
 await open('sync');await act('toggleOffline');assert.equal(await value(()=>db.queue),0)
 await open('newTenant');await field('name','Demo business');await field('rent','130000');await act('saveTenant')
 assert.equal(await value(()=>person().name),'Demo business')
 await open('review');await act('reviewRow:0');await field('year','2026');await field('rent','350000');await field('opening','0');await field('credit','0');await act('saveReview')
 assert.equal(await value(()=>sample()[0].ready),true)
 if(issues.length)throw Error(issues)
 console.log('Passed interaction checks')
 }finally{await b.close()}
})().catch(e=>{console.error(e);process.exitCode=1})
