
const groups=[
 ['Overview','home','tenant','pay'],
 ['Rent collection','status','due','months'],
 ['Payments','pick','success','receipt'],
 ['Money','finance','payments','receipts'],
 ['Tenant directory','tenants','manage','ledger'],
 ['Tenant records','newTenant','editTenant','archive'],
 ['Rooms','rooms','room','newRoom'],
 ['Rental terms','agreements','agreement','adjust'],
 ['Contract changes','renew','endLease','tenantReceipts'],
 ['Reminders','reminders','template','preview'],
 ['Message handoff','composer','finished','account'],
 ['Expenses','expenses','expense','newExpense'],
 ['Maintenance','repairs','job','newJob'],
 ['Documents','documents','document','upload'],
 ['Import review','import','review','reviewRow'],
 ['Corrections','history','audit','reverse'],
 ['Recovery','recovery','backup','restore'],
 ['Settings','more','settings','sync'],
 ['Access & navigation','signin','screens','reset'],
 ['Additional views','monthly','editExpense','smsPreview'],
 ['Monthly reports','monthTotals','payers','covered']
]
const names=Object.fromEntries(groups.flatMap(g=>g.slice(1)).map((id,i)=>[id,[
'Home','Tenant overview','Record payment','Rent status','Payments due','Statement period','Choose a tenant','Payment saved','Receipt','Money overview','Payment history','All receipts','Tenants','Tenant details','Statement','New tenant','Edit tenant','Archive tenant','Rooms','Room details','Add room','Agreements','Agreement details','Adjust rent','Renew agreement','End agreement','Tenant receipts','Select recipients','Message template','Message preview','Private handoff','Review complete','Account','Expenses','Expense details','Add expense','Maintenance','Repair details','Report repair','Documents','Document details','Add document','Document import','Review list','Review entry','Activity history','Change details','Reverse payment','Recovery','Daily backups','Full recovery','More','Settings','Offline & sync','Welcome','Screen directory','Reset preview','Closed statement','Edit expense','SMS preview','Monthly totals','Who paid','Rent covered'
][i]]))
const params=new URLSearchParams(location.search)
const proof=params.has('proof')
const isWide=()=>!proof&&!window.DemoAndroid&&window.innerWidth>600
function screen(r){
 const contents=reportScreen(r)||moneyView(r)||peopleView(r)||operationsView(r)||reminderView(r)||settingsView(r)
 if(!contents)throw new Error('Missing screen '+r)
 return `<div class="device"><div class="status">9:41<i></i><span>${ico('Signal',15)}${ico('Wifi',15)}${ico('BatteryFull',19)}</span></div>${contents}<div class="gesture"></div><div class="toast" role="status"></div></div>`
}
function starter(r){
 const state=defaults()
 if(r==='covered'){state.basis='Rent covered';state.reportMonth=monthName(-1)}
 if(r==='payers'){state.byTenant=true;state.paySort='Highest amount'}
 if(r==='monthly')state.period='December 2026'
 if(r==='smsPreview'){state.tid=1;state.selection=[0,1];state.cursor=1;state.channels[1]='SMS'}
 if(r==='reminders')state.filter='Due'
 if(r==='room')state.room=vacant()[0]||'A12'
 if(r==='archive')state.tid=active().find(t=>!due(t)&&!credit(t))?.id??10
 if(r==='audit')state.hid=Math.max(0,db.history.findIndex(x=>x.archived))
 if(r==='receipt'||r==='success'||r==='reverse')state.tid=last().tid
 if(r==='pay')state.n=100000
 if(r==='pay'||r==='tenant'||r==='template'||r==='preview'||r==='reminders'||r==='composer'){
 state.tid=active()[0]?.id??0;state.selection=active().slice(0,2).map(x=>x.id)}
 return state
}
function showGroup(n){mode='gallery';group=n;historyStack=[];render()}
function openRoute(r){mode='single';route=r;st=starter(r);historyStack=[];render()}
function scale(){
 const host=$('.stage');if(!host)return
 const n=mode==='gallery'?3:1
 const scale=Math.min((innerWidth-(n-1)*innerWidth*.016-22)/(394*n),(host.clientHeight-16)/846,1.28)
 host.style.setProperty('--scale',Math.max(0.22,scale))
}
function render(){
 const app=$('#app')
 if(!isWide()){
  app.innerHTML=screen(route);return
 }
 const gallery=mode==='gallery'
 const toolbar=`<div class="studio"><b>${ico('Diamond',22)}Diamond House</b>${tag('Sample data')}<div class="grow"></div>`+(gallery?round('group:-1','ChevronLeft','Previous screens')+`<select aria-label="Screen group" id="group">${groups.map((g,i)=>`<option ${i===group?'selected':''} value="${i}">${String(i+1).padStart(2,'0')}  /  ${g[0]}</option>`).join('')}</select>`+round('group:1','ChevronRight','Next screens')+pill('try','Try the app','Play',true):pill('gallery','All screens','LayoutGrid')+pill('screen:screens','Jump to','List')+pill('try','Home','House'))+'</div>'
 const markup=gallery?groups[group].slice(1).map(r=>{
   st=starter(r);route=r
   return `<section class="frame"><div inert>${screen(r)}</div>${btn('screen:'+r,'','cover','Open '+names[r])}</section>`
 }).join(''):`<section class="frame">${screen(route)}</section>`
 app.innerHTML=toolbar+`<div class="stage">${markup}</div><div class="legend">${gallery?'Choose a screen to interact  ·  Use ← and → to browse all '+groups.length+' sets':'Preview only  ·  Edits last until you reload  ·  No live messages'}</div>`
 if(gallery)$('#group').onchange=e=>showGroup(Number(e.target.value))
 scale()
}
document.addEventListener('keydown',e=>{
 if(['INPUT','TEXTAREA','SELECT'].includes(e.target.tagName))return
 if(mode==='gallery'&&['ArrowRight','ArrowLeft'].includes(e.key))showGroup((group+groups.length+(e.key==='ArrowRight'?1:-1))%groups.length)
 else if(e.key==='Escape'&&mode==='single')back()
})
let wide=isWide()
window.addEventListener('resize',()=>{
 if(wide!==isWide()){wide=isWide();if(mode==='gallery'&&!wide)openRoute('home');else render()}
 scale()
})
if(proof)document.body.classList.add('proof')
if(isWide()&&!params.has('start'))showGroup(0)
else openRoute(params.get('start')||'home')
