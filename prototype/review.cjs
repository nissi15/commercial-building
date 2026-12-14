
const {chromium}=require('playwright-core'),path=require('path'),assert=require('assert')
const url=require('url').pathToFileURL(path.resolve('../outputs/Diamond-House.html')).href
// Keep the Unslop review ideas out of the working screens until approved.
;(async()=>{
 const b=await chromium.launch({executablePath:'C:/Program Files/Google/Chrome/Application/chrome.exe',headless:true})
 try {
 const p=await b.newPage({viewport:{width:394,height:846},deviceScaleFactor:2})
 await p.goto(url)
 await p.evaluate(()=>document.fonts.ready)
 for(const width of [320,360,375,376,394,412,480]){
  await p.setViewportSize({width,height:810})
  for(const id of ['finance','tenants']){
   const ok=await p.evaluate(id=>{
    openRoute(id)
    const heading=document.querySelector('.illustrated')
    const art=heading.querySelector('.cloud'),a=art.getBoundingClientRect()
    const range=document.createRange()
    range.selectNodeContents(heading.querySelector('.sub'))
    const text=range.getBoundingClientRect()
    const below=heading.nextElementSibling.getBoundingClientRect()
    return text.right<a.left && document.querySelector('.head .circle:last-child').getBoundingClientRect().bottom<=a.top+1 && a.bottom<=below.top+4 && getComputedStyle(art).pointerEvents==='none'
   },id)
   assert(ok,`Check cloud placement at ${width}px in ${id}`)
  }
 }
 console.log('Title art checked at 7 widths')
 await p.setViewportSize({width:394,height:846})
 await p.goto(url+'?proof=1')
 await p.evaluate(()=>document.fonts.ready)
 const board=await b.newPage({viewport:{width:846,height:886},deviceScaleFactor:1.5})
 await p.addStyleTag({content:`
 .room-code{display:grid;place-content:center;flex:none;border-radius:12px;background:#eeeff2;width:46px;height:38px;font-size:14px;font-weight:640;color:#40424a;letter-spacing:-.01em}
 .refined .right b,.refined .summary b,.refined .room-code,.refined .mix b{font-variant-numeric:tabular-nums}
 .refined .right b{letter-spacing:-.02em}
 .refined small,.refined .sub{letter-spacing:0;color:#63646b}
 .refined .list .row{min-height:62px;padding:9px 0}
 .refined .view.compact .row{min-height:54px}
 .refined .compact>.card:not(.list){gap:10px;padding:16px}
 .refined .summary .light{color:#494b55}
 .mix>div{display:flex;justify-content:space-between;align-items:center}
 .mix .track{height:8px;border-radius:4px;gap:3px;overflow:hidden}
 .track i{height:100%;flex:var(--n);background:var(--shade)}
 .mix .keys>span{display:flex;flex-direction:column;gap:4px}
 .mix small{display:flex;gap:6px;align-items:center}
 .mix small:before{content:'';width:8px;height:8px;border-radius:3px;background:var(--shade)}
 .mix b{font-size:14px;font-weight:625}
 .refined .summary svg{color:#797b82;margin-left:4px}
 .refined .sectionHead button{font-weight:550}
 .refined .sectionHead h3{font-size:16px}
 `})
 for(const proposal of [false,true]){
 const sources=[]
 for(const id of ['finance','tenants']){
 await p.evaluate(({id,proposal})=>{
  openRoute(id)
  if(!proposal)return
  document.querySelector('.device').classList.add('refined')
  if(id==='tenants'){
   const head=document.querySelector('.filters')
   head.insertAdjacentHTML('afterend',`<div class="spread" style="padding:0 7px"><small>Room & tenant</small><small>Balance · RWF</small></div>`)
   document.querySelector('.list').innerHTML=active().map(t=>{
    const paid=total(payments(t))
    return btn('tenant:'+t.id,`<span class="room-code">${esc(t.room)}</span>`+stack(t.name,t.paused?'Paused':due(t)?paid?'Part paid':'Due '+t.day+' Jan':'Paid')+`<div class="right"><b>${fmt(due(t))}</b></div>`,'row')
   }).join('')
   return
  }
  const entries=db.payments.filter(p=>!p.reversed)
  const methods=['MoMo','Bank','Cash'].map((name,i)=>({name,shade:['#1b1c20','#878a92','#c8cbd3'][i],n:total(entries.filter(p=>p.method===name))}))
  const key=m=>`style="--shade:${m.shade};--n:${m.n}"`
  const mix=card(`<div><h3>By payment method</h3><small>${entries.length} payments · RWF</small></div>
    <div class="track">${methods.map(m=>`<i ${key(m)}></i>`).join('')}</div>
    <div class="keys">${methods.map(m=>`<span ${key(m)}><small>${m.name}</small><b>${fmt(m.n)}</b></span>`).join('')}</div>`,'mix')
  document.querySelector('.pair').outerHTML=mix
  const values=document.querySelectorAll('.summary')
  values[0].firstElementChild.textContent='Due from '+outstanding().length+' tenants'
  values[1].firstElementChild.textContent='Expenses'
  values.forEach(el=>el.querySelector('b').insertAdjacentHTML('beforeend',ico('ChevronRight',14)))
  document.querySelector('.sectionHead button').textContent='All payments'
  document.querySelector('.list').innerHTML=entries.slice(-3).reverse().map(p=>btn('receipt:'+p.id,`<span class="room-code">${person(p.tid).room}</span>`+stack(person(p.tid).name,dateText(p.date)+' · '+p.method)+`<div class="right"><b>${fmt(p.n)}</b></div>`,'row')).join('')
 },{id,proposal})
 const shot=await p.screenshot({omitBackground:true})
 sources.push(`<img src="data:image/png;base64,${shot.toString('base64')}">`)
 }
 await board.setContent(`<style>body{margin:20px;display:flex;gap:18px;background:#e3e6ed}img{width:394px;height:846px;border-radius:32px;box-shadow:0 8px 20px -6px #1f2c4524}</style>${sources.join('')}`)
 await board.evaluate(()=>Promise.all([...document.images].map(i=>i.decode())))
 await board.screenshot({path:'../outputs/Diamond-House-'+(proposal?'Proposed':'Updated')+'.png'})
 }
 }finally{await b.close()}
})().catch(e=>{console.error(e);process.exitCode=1})

