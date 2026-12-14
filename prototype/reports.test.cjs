
const {chromium}=require('playwright-core'),assert=require('node:assert/strict'),path=require('node:path')
const url=require('node:url').pathToFileURL(path.resolve('../outputs/Diamond-House.html')).href
;(async()=>{
 const browser=await chromium.launch({executablePath:'C:/Program Files/Google/Chrome/Application/chrome.exe',headless:true})
 try{
  const p=await browser.newPage({viewport:{width:394,height:846},isMobile:true,hasTouch:true})
  const errors=[]
  p.on('pageerror',e=>{errors.push(e.message);console.log(e.message)})
  p.setDefaultTimeout(3000)
  const act=async id=>p.locator(`[data-act="${id}"]`).first().click()
  const select=(name,v)=>p.locator(`[name="${name}"]`).selectOption({label:v})
  const set=(name,v)=>p.locator(`[name="${name}"]`).fill(v)
  const value=fn=>p.evaluate(fn)
  await p.goto(url)
  await act('finance');await act('monthTotals')
  assert.deepEqual(await value(()=>monthReport('Received').map(x=>[x.m,x.n,x.count])),[['January 2027',8400000,37],['December 2026',10250000,44],['November 2026',10750000,45]])
  await select('monthSort','Highest amount')
  assert.match(await p.locator('.monthLine').first().innerText(),/November 2026/)
  await act('viewMonth:November 2026')
  await set('reportQuery','Nova Print')
  assert.equal(await p.locator('.reportResults .row').count(),2)
  await act('groupPay:Tenants')
  assert.equal(await p.locator('.reportResults .row').count(),1)
  assert.match(await p.locator('.reportResults').innerText(),/500,000/)
  await act('payer:1');await act('receipt:12002')
  assert.match(await p.locator('.ticket').innerText(),/December 2026/)
  assert.equal(await p.locator('[data-act=reverse]').count(),0)
  await act('back');await act('back');await act('basis:Rent covered')
  await select('reportMonth','December 2026')
  assert.match(await p.locator('.reportResults').innerText(),/250,000/)
  await set('reportQuery','');await select('paySort','Room A–Z')
  assert.match(await p.locator('.reportResults .row').first().innerText(),/A01/)
  await select('paySort','Highest amount')
  assert.match(await p.locator('.reportResults .row').first().innerText(),/350,000/)
  await p.evaluate(()=>openRoute('pay'))
  await set('n','500000');await act('savePay')
  assert.deepEqual(await value(()=>monthReport('Received').map(x=>[x.n,x.count])),[[8900000,37],[10250000,44],[10750000,45]])
  assert.deepEqual(await value(()=>monthReport('Rent covered').map(x=>x.n)),[350000,8550000,10500000,10500000])
  await act('receipt:46');await act('reverse');await act('doReverse')
  assert.deepEqual(await value(()=>monthReport('Rent covered').map(x=>x.n)),[8400000,10500000,10500000])
  await p.evaluate(()=>openRoute('pay'));await select('alloc','February 2027');await act('savePay')
  assert.deepEqual(await value(()=>monthReport('Rent covered').map(x=>x.n)),[100000,8400000,10500000,10500000])
  await p.evaluate(()=>openRoute('payments'));await act('basis:Rent covered');await select('reportMonth','February 2027')
  assert.match(await p.locator('.reportResults .row').first().innerText(),/Kivu Studio/)
  for(const width of [320,360,394,412]){
   await p.setViewportSize({width,height:810})
   for(const id of ['monthTotals','payments','payers','covered']){
    const out=await p.evaluate(id=>{
      openRoute(id)
      return [...document.querySelectorAll('.reportCard,.controls,.picker,.filters,.row,.monthsList')].filter(el=>el.scrollWidth>el.clientWidth+2).map(el=>el.className)
    },id)
    assert.deepEqual(out,[])
   }
  }
  assert.deepEqual(errors,[])
  console.log('Monthly income, advance allocations, unique payers, filtered totals, sorting, closed receipts and reversal checks passed.')
 }finally{await browser.close()}
})().catch(e=>{console.error(e);process.exitCode=1})

