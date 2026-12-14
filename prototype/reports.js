
// Reporting distinguishes a receipt's deposit date from the period it settles.
// Historical examples are immutable, even after editing this month's rent.
const monthName=index=>new Date(2027,index,1).toLocaleDateString('en-GB',{month:'long',year:'numeric'})
function monthKey(s){
 const d=new Date('1 '+s)
 return d.getFullYear()*12+d.getMonth()
}
const receivedPeriod=p=>new Date(p.date+'T12:00:00').toLocaleDateString('en-GB',{month:'long',year:'numeric'})
const closedReceipts=[-2,-1].flatMap(offset=>db.tenants.map(t=>{
 const id=(offset===-2?11001:12001)+t.id
 const advance=offset===-1&&t.id===1
 return {id,tid:t.id,n:t.rent,method:['Bank','MoMo','Cash'][t.id%3],
  date:advance?'2026-11-29':`2026-${offset===-2?'11':'12'}-${t.id===0?'20':String(t.id%14+4).padStart(2,'0')}`,
  closed:true,alloc:monthName(offset),ref:'',name:t.name,room:t.room}
}))
const cashEntries=()=>closedReceipts.concat(db.payments)
const paidRows=()=>cashEntries().filter(p=>!p.reversed)
const paymentName=p=>p.name||person(p.tid).name
const paymentRoom=p=>p.room||person(p.tid).room
const orderByDate=(a,b)=>b.date.localeCompare(a.date)||b.id-a.id
const tenantCount=entries=>new Set(entries.map(p=>p.tid)).size
const monthExpenses=m=>m===month?total(db.expenses):m===monthName(-1)?480000:515000
const periodIncome=m=>total(paidRows().filter(p=>receivedPeriod(p)===m))

// Recompute from non-reversed receipts. Never add allocation slices to cash totals.
function allocations(){
 const result=[],used=new Map()
 for(const p of paidRows()){
  if(p.closed){result.push(p);continue}
  const t=person(p.tid)
  let left=p.n
  for(let i=p.alloc===monthName(1)?1:0;left>0&&i<12;i++){
   if(i>0&&(t.paused||t.ended||monthKey(monthName(i))>monthKey(new Date(t.end+'T12:00:00').toLocaleDateString('en-GB',{month:'long',year:'numeric'}))))break
   const key=t.id+'/'+i,prior=used.get(key)||0
   const n=Math.min(left,Math.max(0,(i?t.rent:rent(t))-prior))
   if(!n)continue
   result.push({...p,n,alloc:monthName(i)})
   used.set(key,prior+n)
   left-=n
  }
  if(left)result.push({...p,n:left,alloc:'Unallocated credit'})
 }
 return result
}
function receiptPeriods(p){
 if(p.reversed)return sum('Applied to',p.alloc)
 const parts=allocations().filter(x=>x.id===p.id)
 return parts.length===1?sum('Applied to',parts[0].alloc):parts.map(x=>sum(x.alloc,fmt(x.n)+' RWF')).join('')
}
const reportBasis=['Received','Rent covered']
const paymentOrders=['Newest first','Oldest first','Highest amount','Lowest amount','Tenant A–Z','Room A–Z']
const sortMonthOrders=paymentOrders.slice(0,4)
function compareEntries(order){
 const names=(x,y)=>x.localeCompare(y,'en',{numeric:true,sensitivity:'base'})
 return (a,b)=>{
  const compared=order==='Highest amount'?b.n-a.n:order==='Lowest amount'?a.n-b.n:
    order==='Oldest first'?orderByDate(b,a):order==='Tenant A–Z'?names(paymentName(a),paymentName(b)):
    order==='Room A–Z'?names(paymentRoom(a),paymentRoom(b)):0
  return compared||orderByDate(a,b)
 }
}
function monthReport(basis){
 const rentView=basis===reportBasis[1]
 const entries=rentView?allocations():paidRows()
 const periods=new Map([month,monthName(-1),monthName(-2)].map(m=>[m,[]]))
 for(const p of entries){
  const m=rentView?p.alloc:receivedPeriod(p)
  if(!periods.has(m))periods.set(m,[])
  periods.get(m).push(p)
 }
 return Array.from(periods,([m,rows])=>({m,n:total(rows),count:tenantCount(rows),rows})).sort((a,b)=>{
  if(a.m==='Unallocated credit'||b.m==='Unallocated credit')return a.m==='Unallocated credit'?1:-1
  return monthKey(b.m)-monthKey(a.m)
 })
}
const selectReport=(key,label,values,current,icon)=>`<label class="picker">${ico(icon,16)}<select name="${key}" aria-label="${label}">${values.map(v=>`<option ${current===v?'selected':''}>${esc(v)}</option>`).join('')}</select>${ico('ChevronDown',14)}</label>`
const countText=(n,s)=>n+' '+s+(n===1?'':'s')
const basisHelp=b=>b==='Received'?'By payment date, including advances. Reversed payments are excluded.':'By the rent month each payment covers, even when paid early.'
function allMonths(){
 const summaries=monthReport(st.basis)
 const order=st.monthSort
 const timeline=summaries.slice()
 if(order==='Oldest first')timeline.reverse()
 if(order==='Highest amount')timeline.sort((a,b)=>b.n-a.n)
 if(order==='Lowest amount')timeline.sort((a,b)=>a.n-b.n)
 const largest=Math.max(...summaries.map(x=>x.n),1)
 const bars=timeline.map(({m,n,count,rows})=>btn('viewMonth:'+m,`
  <div class="spread"><b>${esc(m)}</b><b class="num">${fmt(n)}</b></div>
  <div class="track"><i style="width:${100*n/largest}%"></i></div>
  <div class="spread"><small>${countText(count,'tenant')} · ${countText(rows.length,'payment')}</small>${ico('ArrowUpRight',15)}</div>`,'monthLine')).join('')
 return page(header()+title('Monthly totals','Diamond House · RWF')+
  opts(reportBasis,st.basis,'basis')+
  `<div class="spread"><h3>By month</h3>${selectReport('monthSort','Sort months',sortMonthOrders,order,'ArrowDownUp')}</div>`+
  card(bars,'monthsList')+note(basisHelp(st.basis))+note('Choose a month to see the tenants and their payments.'))
}
function reportData(){
 const choices=monthReport(st.basis)
 const data=choices.find(o=>o.m===st.reportMonth)||choices.find(o=>o.m===month)
 const q=st.query.trim().toLowerCase()
 let visible=data.rows.filter(p=>[paymentName(p),paymentRoom(p),number(p),p.method].join(' ').toLowerCase().includes(q))
 if(st.byTenant){
  const grouped=new Map()
  for(const p of visible){
   const old=grouped.get(p.tid)
   grouped.set(p.tid,{...(old&&old.date>p.date?old:p),n:(old?.n||0)+p.n,parts:[...(old?.parts||[]),p]})
  }
  visible=Array.from(grouped.values())
 }
 return {choices,data,visible:visible.sort(compareEntries(st.paySort))}
}
function reportRows(){
 const {visible}=reportData()
 const rows=visible.map(p=>{
  const sub=st.byTenant?countText(p.parts.length,'payment')+' · '+dateText(p.date):
    dateText(p.date)+' · '+p.method
  const caption=st.byTenant?'':st.basis==='Received'?number(p):'Rent applied'
  return btn((st.byTenant?'payer:':'receipt:')+(st.byTenant?p.tid:p.id),
   `<span class="roomCode">${esc(paymentRoom(p))}</span>`+stack(paymentName(p),sub)+
   `<div class="stack right"><b class="num">${fmt(p.n)}</b>${caption?`<small>${esc(caption)}</small>`:''}</div>`,'row')
 }).join('')
 return (st.query.trim()?`<div class="spread matched"><small>Matching total</small><b>${fmt(total(visible))} RWF</b></div>`:'')+
   list(rows)+note(basisHelp(st.basis))
}
function paymentReport(){
 const {choices,data}=reportData()
 const monthChoice=selectReport('reportMonth','Month',choices.map(o=>o.m),data.m,'CalendarDays')
 const sort=selectReport('paySort','Sort payments',paymentOrders,st.paySort,'ArrowDownUp')
 const summary=card(`<div class="spread">${monthChoice}${btn('monthTotals','All months '+ico('ChevronRight',14),'inline')}</div>`+
  amount(data.n)+`<div class="sub">${countText(data.count,'tenant')} · ${countText(data.rows.length,'payment')}</div>`,'reportCard')
 const view=opts(['Payments','Tenants'],st.byTenant?'Tenants':'Payments','groupPay')
 const find=`<label class="search">${ico('Search',18)}<input type="search" aria-label="Find payments" placeholder="Tenant, room, receipt or method" value="${esc(st.query)}" name="reportQuery"></label>`
 return page(header(round('receipts','ReceiptText','Receipts'))+title('Payments')+
  opts(reportBasis,st.basis,'basis')+summary+find+
  `<div class="spread controls">${view}${sort}</div><div class="reportResults">${reportRows()}</div>`,
  cta('pick','Record payment','Plus'),'','report')
}
function payerView(){
 const {data}=reportData(),t=person()
 const items=data.rows.filter(x=>x.tid===t.id).sort(orderByDate)
 return page(header()+title(t.name,'Room '+t.room)+card(`<div class="sub">${st.basis==='Received'?'Payments received':'Rent covered'} · ${esc(data.m)}</div>`+amount(total(items))+`<span class="sub">${countText(items.length,'payment')}</span>`)+label('Payment details')+
 list(items.map(p=>row('receipt:'+p.id,'ReceiptText',number(p),dateText(p.date)+' · '+p.method,fmt(p.n),'RWF')).join(''))+note(basisHelp(st.basis)),cta('tenant:'+t.id,'Open tenant','UserRound'))
}
function reportScreen(r){
 switch(r){
 case 'monthTotals':return allMonths()
 case 'payments':case 'payers':case 'covered':return paymentReport()
 case 'payer':return payerView()
 }
}
document.addEventListener('change',e=>{
 if(!['monthSort','paySort','reportMonth'].includes(e.target.name))return
 st[e.target.name]=e.target.value
 render()
})
document.addEventListener('input',e=>{
 if(e.target.name!=='reportQuery')return
 st.query=e.target.value
 $('.reportResults').innerHTML=reportRows()
})

