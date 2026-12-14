
let timer
function toast(s){const el=$('.toast');if(!el)return;el.innerHTML=`<span>${esc(s)}</span>`;clearTimeout(timer);timer=setTimeout(()=>el.replaceChildren(),3000)}
function go(r,extra={},replace=false){
 if(!replace)historyStack.push([route,stored(),$('.view')?.scrollTop||0])
 route=r;st={...st,filter:'All',...extra};render()
}
function back(){
 const previous=historyStack.pop()
 if(previous){[route,st]=previous;render();$('.view').scrollTop=previous[2]}
 else if(isWide()&&mode==='single')showGroup(group)
 else openRoute('home')
}
window.backPreview=()=>{if(!historyStack.length&&route==='home')return false;back();return true}
function fieldValues(){let obj={};for(const input of document.querySelectorAll('main [name]'))obj[input.name]=input.type==='checkbox'?input.checked:input.value.trim();return obj}
function refresh(){let y=$('.view').scrollTop;render();$('.view').scrollTop=y}
function copy(text){
 if(window.DemoAndroid){window.DemoAndroid.copy(text);toast('Copied to clipboard')}
 else if(navigator.clipboard?.writeText)navigator.clipboard.writeText(text).then(()=>toast('Copied to clipboard')).catch(()=>toast('Select and copy the text manually'))
 else {const area=document.createElement('textarea');area.value=text;document.body.append(area);area.select();const done=document.execCommand('copy');area.remove();toast(done?'Copied to clipboard':'Copy unavailable')}
}
document.addEventListener('input',e=>{
 const el=e.target,k=el.name
 if(k==='search'){
  let matched=0
  for(const row of document.querySelectorAll('.list .row')){
   const visible=row.innerText.toLowerCase().includes(el.value.toLowerCase())||row.textContent.toLowerCase().includes(el.value.toLowerCase())
   row.style.display=visible?'flex':'none';if(visible)matched++
  }
  $('.noResult')?.remove()
  if(!matched&&$('.list .row'))$('.list').insertAdjacentHTML('beforeend','<div class="empty noResult">No results</div>')
 }
 if(route==='pay'){
  if(k==='n'){st.n=Number(el.value.replace(/\D/g,'').slice(0,9));el.value=st.n?fmt(st.n):'';el.style.width=Math.max(2,el.value.length*.58)+'em';el.style.fontSize=el.value.length>=9?'27px':''}
  if(['alloc','date','ref'].includes(k))st[k]=el.value
  $('#after').innerHTML=afterPay()
 }
 if(k==='template')st.template=el.value
})
document.addEventListener('click',e=>{
 const target=e.target.closest('[data-act]');if(!target)return
 const [a,...rest]=target.dataset.act.split(':'),v=rest.join(':'),id=Number(v)
 if(a==='gallery')return showGroup(group)
 if(a==='group')return showGroup((group+id+groups.length)%groups.length)
 if(a==='screen')return openRoute(v)
 if(a==='try')return openRoute('home')
 if(a==='back')return back()
 if(a==='home'){st=defaults();historyStack=[];route='home';render();return}
 const t=person(),p=receipt(),f=fieldValues(),j=db.jobs.find(x=>x.id===st.jid),h=db.history[st.hid||0]
 const invalid=s=>toast(s)
 switch(a){
 case 'monthlyExp':go('monthly');return
 case 'basis':st.basis=v;if(!monthReport(v).some(x=>x.m===st.reportMonth))st.reportMonth=month;render();return
 case 'groupPay':st.byTenant=v==='Tenants';render();return
 case 'viewMonth':go('payments',{reportMonth:v,query:''});return
 case 'payer':go('payer',{tid:id});return
 case 'payments':go('payments',{reportMonth:st.period,basis:'Received',query:'',byTenant:false});return
 case 'monthTotals':go('monthTotals',{query:'',basis:['payments','payers','covered'].includes(route)?st.basis:'Received'});return
 case 'filter':st.filter=v;render();return
 case 'period':if(historyStack.length)back();route='home';st.period=v;render();return
 case 'tenant':case 'agreement':go(a,{tid:id});return
 case 'pay':go('pay',{tid:id,n:due(person(id))||person(id).rent,date:iso,method:'MoMo',ref:'',alloc:'Oldest unpaid'});return
 case 'method':st.method=v;refresh();return
 case 'savePay':{
  if(!validAmount(st.n)||!st.date||!st.date.startsWith('2027-01-'))return invalid('Use a positive amount and a January 2027 date')
  if(t.archived)return invalid('Restore this tenant before recording a payment')
  const next={id:last().id+1,name:t.name,room:t.room,n:st.n,date:st.date,tid:t.id,method:st.method,ref:st.ref,alloc:st.alloc}
  db.payments.push(next);audit('Payment recorded',t.name+' · '+fmt(st.n)+' RWF',{pid:next.id})
  go('success',{pid:next.id},true);return
 }
 case 'receipt':go('receipt',{pid:id,tid:person(cashEntries().find(p=>p.id===id)?.tid).id});return
 case 'copyReceipt':copy(`Diamond House · Sample ${number(p)} ${p.reversed?'REVERSED':''}\n${person(p.tid).name} · ${person(p.tid).room}\n${fmt(p.n)} RWF · ${p.method}\n${dateText(p.date)} · ${p.alloc}`);return
 case 'reverse':if(p.closed)return invalid('Closed receipt');if(p.reversed)return toast('This payment is already reversed');go('reverse');return
 case 'doReverse':if(p.closed||p.reversed)return toast('Already reversed');p.reversed=true;audit('Payment reversed',number(p)+' · '+f.reason,{pid:p.id});go('receipt',{},true);toast('Balance updated');return
 case 'rooms':case 'repairs':go(a,{filter:v||'All'});return
 case 'room':go('room',{room:v});return
 case 'saveRoom':{
  const code=f.room.toUpperCase()
  if(!/^[A-Z0-9-]{1,12}$/.test(code)||db.rooms.includes(code))return invalid('Use a new room code')
  db.rooms.push(code);audit('Room added',code);go('room',{room:code},true);return
 }
 case 'assign':go('newTenant',{assign:st.room});return
 case 'saveTenant':{
  const codes=[...new Set(f.room.toUpperCase().split(',').map(s=>s.trim()))]
  const newOne=route==='newTenant'
  if(!f.name||!validAmount(+f.rent)||!(+f.day>=1&&+f.day<=31&&Number.isInteger(+f.day))||!f.start||f.end<f.start)return invalid('Check name, rent and agreement dates')
  if(codes.some(s=>!/^[A-Z0-9-]{1,12}$/.test(s)||(roomOwner(s)&&(newOne||roomOwner(s).id!==t.id))))return invalid('Choose valid, available rooms')
  const before=newOne?null:{...t}
  const x=newOne?{id:db.tenants.length,opening:0,adj:0}:t
  Object.assign(x,f,{room:codes.join(', '),rent:+f.rent,day:+f.day})
  if(newOne)db.tenants.push(x)
  for(const code of codes)if(!db.rooms.includes(code))db.rooms.push(code)
  audit(newOne?'Tenant added':'Tenant updated',x.name,{before,tid:x.id})
  go('tenant',{tid:x.id},true);return
 }
 case 'saveAdjust':{
  if(!validAmount(+f.rent)||+f.discount<0||+f.discount>+f.rent||!Number.isInteger(+f.discount)||!Number.isInteger(+f.day)||+f.day<1||+f.day>31||!f.reason)return invalid('Check the rent, discount, day and reason')
  audit('Rent adjusted',t.name+' · '+f.reason,{before:{...t},tid:t.id})
  Object.assign(t,{rent:+f.rent,adj:f.paused?0:f.waive?-f.rent:-f.discount,day:+f.day,paused:f.paused})
  go('ledger',{},true);return
 }
 case 'saveLease':if(!f.end||f.end<t.start||(route==='renew'&&f.end<=t.end))return invalid('Check the agreement end date')
 audit(route==='renew'?'Agreement renewed':'Agreement ended',t.name+' · '+dateText(t.end),{before:{...t},tid:t.id})
 t.end=f.end;t.ended=route==='endLease';go('agreement',{},true);return
 case 'doArchive':if(due(t)||credit(t))return invalid('Settle this tenant’s balance first')
 t.archived=true;audit('Tenant archived',t.name+' · '+t.room,{archived:true,tid:t.id});historyStack=[];go('tenants',{},true);return
 case 'reviewRow':go('reviewRow',{review:id});return
 case 'saveReview':if(!f.room||!validAmount(+f.rent)||!(+f.year>=2000&&+f.year<=2100)||!(+f.day>=1&&+f.day<=31)||f.opening===''||f.credit===''||+f.opening<0||+f.credit<0)return invalid('Complete the date, rent, room and balances')
 st.drafts=sample();Object.assign(st.drafts[st.review],f,{ready:true});if(historyStack.length)historyStack.at(-1)[1].drafts=st.drafts
 if(historyStack.at(-1)?.[0]==='review')back();else go('review',{},true);return
 case 'confirmReview':if(sample().some(x=>!x.ready))return invalid('Check each sample row first');go('import',{},true);toast('Examples reviewed · No live import');return
 case 'expense':go('expense',{eid:id});return
 case 'saveExpense':{
 if(!f.name||!validAmount(+f.n)||!f.date?.startsWith('2027-01'))return invalid('Add a description, amount and January date')
 const x=route==='newExpense'?{id:db.expenses.length}:db.expenses.find(e=>e.id===st.eid)
 Object.assign(x,f,{n:+f.n});if(route==='newExpense')db.expenses.unshift(x)
 audit('Expense saved',x.name+' · '+fmt(x.n)+' RWF');go('expense',{eid:x.id},true);return
 }
 case 'job':go('job',{jid:id});return
 case 'newJob':go('newJob',{jobLocation:route==='room'?st.room:'Shared areas'});return
 case 'saveJob':if(!f.name)return invalid('Describe the issue')
 db.jobs.unshift({...f,id:db.jobs.length,date:iso,status:'Open'});audit('Repair reported',f.name);go('job',{jid:db.jobs[0].id},true);return
 case 'beginJob':j.status='In progress';audit('Repair started',j.name);refresh();return
 case 'closeJob':if(j.status==='Complete')return
 if(f.cost&&+f.cost!==0&&!validAmount(+f.cost))return invalid('Check the repair cost')
 if(+f.cost>0)db.expenses.unshift({id:db.expenses.length,name:j.name,cat:'Repairs',n:+f.cost,room:j.room,date:iso,job:j.id})
 j.status='Complete';audit('Repair completed',j.name);refresh();toast('Repair completed');return
 case 'document':go('document',{doc:id});return
 case 'saveFile':if(!f.file)return invalid('Enter a sample file name')
 db.files.push({name:f.file,kind:f.kind,tid:active().find(x=>x.name===f.tenant).id,date:iso});audit('Document listed',f.file);go('document',{doc:db.files.length-1},true);return
 case 'reminders':go('reminders',{selection:route==='template'?st.selection:[],filter:'Due',cursor:0});return
 case 'remind':go('template',{selection:[id],cursor:0});return
 case 'select':st.selection=st.selection.includes(id)?st.selection.filter(x=>x!==id):[...st.selection,id];refresh();return
 case 'selectAll':if(st.selection.length){st.selection=[];refresh();return}st.selection=[...document.querySelectorAll('[data-act^="select:"]')].filter(b=>b.style.display!=='none').map(b=>+b.dataset.act.split(':')[1]);refresh();return
 case 'template':if(!recipients().length)return invalid('Choose at least one tenant')
 go('template');return
 case 'insert':{const el=$('textarea');el.setRangeText('{'+v+'}',el.selectionStart,el.selectionEnd,'end');st.template=el.value;el.focus();return}
 case 'toggleChannel':st.channels[id]=channelFor(person(id))==='SMS'?'WhatsApp':'SMS';refresh();return
 case 'preview':if(!st.template.trim()||!recipients().length)return invalid('Choose tenants and add a message')
 go('preview',{cursor:0});return
 case 'channel':st.channels[recipients()[st.cursor].id]=v;refresh();return
 case 'copyMessage':copy(personalize(recipients()[st.cursor]));return
 case 'next':go(st.cursor+1<recipients().length?'preview':'finished',{cursor:Math.min(st.cursor+1,recipients().length-1)},true);return
 case 'audit':go('audit',{hid:id});return
 case 'undo':{
 if(h.undone)return invalid('Already restored')
 if(h.archived&&h.tid==null){
 if(roomOwner('D12'))return invalid('D12 already has a tenant')
 db.tenants.push({...person(0),id:db.tenants.length,name:'Hill Press',contact:'',room:'D12',paused:true,adj:0})
 }else{
 const who=person(h.tid),original=h.before||who
 if(original.room.split(', ').some(code=>roomOwner(code)&&roomOwner(code)!==who))return invalid('Room already assigned')
 if(db.history.slice(0,db.history.indexOf(h)).some(e=>e.tid===h.tid&&e.before&&!e.undone))return invalid('Undo the newer change first')
 Object.assign(who,original,{archived:false})
 }
 h.undone=true;audit('Record restored',h.detail);go('history',{},true);toast('Restored');return
 }
 case 'toggleOffline':db.online=!db.online;if(db.online)db.queue=0;refresh();return
 case 'confirmReset':db=seed();openRoute('home');toast('Sample records reset');return
 default:if(names[a]||a==='reset')go(a);else toast('Open the screen gallery')
 }
})
