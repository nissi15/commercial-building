
const $=s=>document.querySelector(s)
const esc=s=>String(s??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]))
const fmt=n=>Math.abs(n).toLocaleString('en-US')
const short=n=>(n>=1e6?+(n/1e6).toFixed(3)+'M':n>=1000?+(n/1000).toFixed(2)+'K':fmt(n))
const amount=(n,small=false)=>`<div class="money ${small?'sm':fmt(n).length>10?'long':''}">${small?short(n):fmt(n)} <span>RWF</span></div>`
const ico=(name,size=19)=>`<svg width="${size}" height="${size}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" stroke-linecap="round" aria-hidden="true">${icons[name]||icons.Circle}</svg>`
const btn=(act,label,cls='',title='')=>`<button type="button" data-act="${esc(act)}" class="${cls}" ${title?`aria-label="${esc(title)}" title="${esc(title)}"`:''}>${label}</button>`
const round=(a,ic,l)=>btn(a,ico(ic),'circle',l)
const pill=(a,t,i='',on=false)=>btn(a,(i?ico(i,16):'')+esc(t),'pill '+(on?'chosen':''))
const cta=(a,label,i='',cls='')=>btn(a,(i?ico(i,18):'')+esc(label),'primary '+cls)
const tag=(s,cls='',i='')=>`<span class="tag ${cls}">${i?ico(i,14):''}${esc(s)}</span>`
const card=(v,cl='')=>`<div class="card ${cl}">${v}</div>`
const list=v=>card(v||'<div class="empty">No matching records</div>','list')
const title=(t,sub='',art='')=>`<div class="title${art?' illustrated':''}"><h1>${esc(t)}</h1>${sub?`<span class="sub">${esc(sub)}</span>`:''}${art}</div>`
// The cloud rests on the next card. The title reserves its width at narrow sizes.
const cloud=`<svg class="cloud" viewBox="0 0 104 72" aria-hidden="true" focusable="false"
  fill="none" stroke="currentColor" stroke-width="1.55" stroke-linecap="round" stroke-linejoin="round">
  <path d="M31 53 Q28 63 20 65 M69 53 Q73 63 81 65 M40 56 L38 67 M59 56 L61 67"/>
  <path fill="var(--canvas)" d="M24 41 C13 35 15 20 27 20 C26 6 41 3 49 11
    C56 -1 72 4 72 17 C87 15 91 31 82 38 C91 49 80 60 69 55
    C66 67 49 68 45 57 C33 64 20 55 24 41Z"/>
  <path stroke-width="1.95" d="M38 32 Q40.5 28 43 32 M60 31 Q62.5 27 65 31 M43 42 Q51 51 60 41"/>
  <path d="M7 21 L15 20 M11 16 L11 25 M89 9 L99 8 M94 3 L94 14"/>
  <path fill="white" d="M15 68 C14 62 27 62 27 68 Q27 71 24 69 Q22 72 20 69 Q17 71 15 68Z
    M75 68 C75 62 87 62 87 68 Q86 71 83 69 Q81 72 79 69 Q76 71 75 68Z"/>
  <path d="M20 69 L20 67 M24 69 L24 67 M79 69 L79 67 M83 69 L83 67"/>
</svg>`
const line='<div class="divider"></div>'
const note=t=>`<p class="note">${esc(t)}</p>`
const label=(t,more='',a='')=>`<div class="sectionHead"><h3>${esc(t)}</h3>${a?btn(a,esc(more)):''}</div>`
const sum=(l,r,em=false)=>`<div class="summary ${em?'em':''}"><span class="light">${esc(l)}</span><b>${esc(r)}</b></div>`
const iconBox=i=>`<span class="glyph">${ico(i,17)}</span>`
const stack=(a,b)=>`<div class="stack grow"><b>${esc(a)}</b>${b?`<small>${esc(b)}</small>`:''}</div>`
function row(a,i,t,sub='',val='',hint=''){
 let body=(i?iconBox(i):'')+stack(t,sub)+(val?`<div class="stack right"><b>${esc(val)}</b>${hint?`<small>${esc(hint)}</small>`:''}</div>`:a?`<span class="chev">${ico('ChevronRight',16)}</span>`:'')
 return a?btn(a,body,'row'):`<div class="row">${body}</div>`
}
const field=(key,t,val='',type='text',ic='',ph='')=>`<label class="field"><span>${ic?ico(ic,17):''}${esc(t)}</span>${Array.isArray(type)?`<select name="${key}">${type.map((x,j)=>`<option value="${esc(x)}" ${x==val?'selected':''}>${esc(x)}</option>`).join('')}</select>`:type=='textarea'?`<textarea rows="4" name="${key}" placeholder="${esc(ph)}">${esc(val)}</textarea>`:`<input type="${type}" name="${key}" ${type==='checkbox'?(val?'checked':''):`value="${esc(val)}"`} ${type=='number'?'inputmode="numeric" min="0"':''} placeholder="${esc(ph)}">`}</label>`
const opts=(values,active,act)=>`<div class="filters">${values.map(v=>btn(act+':'+v,esc(v),active==v?'selected':'')).join('')}</div>`
const grid=v=>`<div class="pair">${v}</div>`
const stat=(a,i,n,t)=>btn(a,ico(i)+`<b class="number">${esc(n)}</b><span>${esc(t)}</span>`,'card metric')
const search=ph=>`<label class="search">${ico('Search',18)}<input type="search" aria-label="${ph}" placeholder="${ph}" name="search"></label>`
const tabs=[['home','House','Home'],['tenants','Users','Tenants'],['finance','ChartNoAxesColumn','Money'],['more','Settings','More']]
const ink=(body,cls='art')=>`<svg class="${cls}" aria-hidden="true" viewBox="0 0 64 64" fill="none" stroke="currentColor">${body}</svg>`
const glint='<path d="M10 2Q10 10 2 11Q10 12 10 20Q11 12 18 11Q11 10 10 2Z"/>'
const cash=ink(`${glint}<g transform="rotate(-22 33 37)"><path d="M7 23L56 24L57 51L8 51Z M21 23L56 18L58 24 M11 29L13 29 M51 29L53 29 M12 46H14 M51 46H53 M22 37Q22 27 32 27Q42 27 42 37Q42 47 32 47Q22 47 22 37 M28 35V36 M36 35V36 M28 39Q32 44 36 39"/></g>`,'doodle')
const slip=ink(`<g transform="translate(43 -1)">${glint}</g><g transform="rotate(-14 29 36)"><path d="M10 7H46V58L40 54L35 58L29 54L23 58L17 54L10 58Z M22 18V19 M33 18V19 M23 23Q28 29 33 23 M17 34H39 M17 40H37"/></g>`,'receiptArt')
function nav(tab){return `<div class="bottom">${tab==='home'?cash:''}<nav class="nav">${tabs.map(([k,i,l])=>btn(k,ico(i,21),'tab '+(k==tab?'active':''),l)).join('')}</nav></div>`}
const header=(extra='',mid='')=>`<div class="head">${round('back','ArrowLeft','Back')}<span class="sub">${esc(mid)}</span>${extra||'<span style="width:38px"></span>'}</div>`
function page(content,foot='',tab='',cls=''){
 return `<main class="view ${cls}">${content}</main>${foot?`<div class="footer">${foot}</div>`:''}${tab?nav(tab):''}`
}
const gauge=(full,total)=>`<div class="heat">${Array.from({length:total},(_,i)=>`<i class="${i<full?'full':''}"></i>`).join('')}</div>`
function plot(key,values){
 const max=Math.max(1,...values)
 if(key==='expenses')return `<div class="bars">${values.map(v=>`<i style="height:${Math.max(3,v/max*100)}%"></i>`).join('')}</div>`
 const pts=values.map((v,i)=>[i*180/Math.max(1,values.length-1),45-v/max*40])
 let d='M'+pts[0].join(' ')
 pts.slice(1).forEach(([x,y],i)=>{const mid=(pts[i][0]+x)/2;d+=` C${mid} ${pts[i][1]},${mid} ${y},${x} ${y}`})
 return `<svg class="plot" viewBox="0 0 180 52" preserveAspectRatio="none"><defs><linearGradient id="shade-${key}" x1="0" y1="0" x2="0" y2="1"><stop stop-color="#aeafb4"/><stop offset="100%" stop-color="#f3f4f7"/></linearGradient></defs><path d="${d}V52H0Z" fill="url(#shade-${key})"/><path d="${d}" fill="none" stroke="#33343a" stroke-width="1.3"/></svg>`
}
const days=['01','04','07','09','11','13','15','17','19']
const iso='2027-01-19',month='January 2027'
const dateText=s=>s?new Date(s+'T12:00:00').toLocaleDateString('en-GB',{day:'numeric',month:'short',year:'numeric'}):'No date'
const seedNames=['Kivu Studio','Nova Print','Vista Lab','Cedar','Form Studio','Luna Design','Fieldwork','Canvas Lab','Bora Books','Northline','House of Clay','Meridian','Blue Nile','Atlas Office','Urban Goods','Kora Works','Sage & Co.','Paper House','Mint Lab','Studio 12','Oasis','Ivory Press','Slope Studio','Bright Path','Willow','Aster','Palm Print','Corner Office','Lakeside','Craft East','Evergreen','Origin','Peak Systems','Arrow','Echo Arts','Orbit Design','Coffee Room','Hub Studio','Copper & Ink','Valley Tech','Maple','Open Office','Index','Oak Design','Flora']
const roomIds=Array.from({length:48},(_,i)=>'ABCD'[Math.floor(i/12)]+String(i%12+1).padStart(2,'0'))
function seed(){
 const fixed=['A12','B04','B09','C02','D01'],codes=fixed.concat(roomIds.filter(s=>!fixed.includes(s)))
 const tenants=seedNames.map((name,id)=>({id,name,room:codes[id],contact:['Aline','David','Mira','John'][id%4],rent:[350,250,300,200,100,350,200,300,250,325][id]*1000||225000,phone:'',day:15,channel:id%3===1?'SMS':'WhatsApp',start:'2027-01-01',end:'2027-12-31',adj:0,opening:0}))
 const payments=tenants.slice(9).reverse().map(t=>({id:t.id,tid:t.id,n:t.rent,date:'2027-01-'+days[t.id%7],method:['Cash','Bank','MoMo'][t.id%3],alloc:'January 2027',ref:''})).sort((a,b)=>a.date.localeCompare(b.date))
 payments.push({id:45,tid:0,n:200000,date:'2027-01-18',method:'MoMo',alloc:month,ref:'DH-0018'})
 const expenses=['Water supply','Security service','Waste collection','Cleaning supplies','Electricity','Light fittings','Plumbing','Cleaning service','Lift maintenance'].map((name,i)=>({id:i,name,date:'2027-01-'+days[i],n:[40,85,45,55,100,65,70,50,110][i]*1000,cat:['Utilities','Services','Services','Supplies','Utilities','Repairs','Repairs','Services','Repairs'][i],room:'Shared areas'})).reverse()
 const jobs=[['Leaking tap','A12','High','Open'],['Door hinge','B04','Normal','In progress'],['Lift maintenance','Shared areas','Normal','Complete']].map(([name,room,priority,status],id)=>({id,name,room,priority,status,date:'2027-01-1'+(9-id),desc:['Replace the tap seal near the sink.','Check the hinge and tighten the screws.','Scheduled service finished.'][id],cost:id===2?110000:0}))
 return {tenants,payments,expenses,jobs,rooms:roomIds.slice(),history:[{name:'Payment recorded',detail:'Kivu Studio · 200,000 RWF',date:'18 Jan',pid:45},{name:'Tenant archived',detail:'Hill Press · D12',date:'16 Jan',archived:true}],files:[{name:'Kivu Studio agreement',tid:0,kind:'Agreement',date:'2027-01-01'}],online:true,queue:0,uploaded:false}
}
let db=seed(),st={},historyStack=[],group=0,mode='single',route='home'
const person=(id=st.tid)=>db.tenants.find(t=>t.id===+id)||db.tenants[0]
const total=items=>items.reduce((a,b)=>a+b.n,0)
const rent=t=>(t.paused?0:t.rent)+t.adj+t.opening
const applied=(p,t)=>p.alloc==='February 2027'?0:p.n
const active=()=>db.tenants.filter(t=>!t.archived)
const payments=t=>db.payments.filter(p=>p.tid===t.id&&!p.reversed)
const bal=t=>rent(t)-payments(t).reduce((a,p)=>a+applied(p,t),0)
const due=t=>Math.max(bal(t),0)
const credit=t=>Math.max(0,-bal(t))+total(payments(t).filter(p=>p.alloc==='February 2027'))
const outstanding=()=>active().filter(t=>due(t)>0)
const collected=()=>total(db.payments.filter(p=>!p.reversed))
const unpaid=()=>outstanding().reduce((a,t)=>a+due(t),0)
const roomOwner=r=>active().find(t=>t.room.split(', ').includes(r))
const vacant=()=>db.rooms.filter(r=>!roomOwner(r))
const last=()=>db.payments[db.payments.length-1]
const receipt=()=>cashEntries().find(p=>p.id===st.pid)||last()
const number=p=>'DH-'+String(p.id).padStart(4,'0')
const defaults=()=>({tid:0,pid:last().id,jid:0,eid:8,room:'A12',method:'MoMo',n:100000,alloc:month,date:iso,ref:'',filter:'All',selection:[0,1],channels:{},template:'Hello {name}, your rent balance for room {room} is {balance} RWF. Thank you, Diamond House.',cursor:0,review:0,doc:0,period:month,reportMonth:month,basis:"Received",byTenant:false,paySort:"Newest first",monthSort:"Newest first",query:""})
const stored=()=>({...st,selection:st.selection.slice(),channels:{...st.channels}})
const personRow=t=>row('tenant:'+t.id,'Building2',t.name,t.room+(t.paused?' · Paused':''),due(t)?fmt(due(t)):credit(t)?fmt(credit(t)):'Paid',due(t)?'Due':credit(t)?'Credit':'')
const payRow=p=>row('receipt:'+p.id,'ArrowDownLeft',person(p.tid).name,`${dateText(p.date)} · ${p.method}`,fmt(p.n),p.reversed?'Reversed':number(p))
const check=(on)=>`<span class="marker ${on?'chosen':''}">${on?ico('Check',15):''}</span>`
const validAmount=n=>Number.isSafeInteger(n)&&n>0&&n<=999999999
function audit(name,detail,extra={}){db.history.unshift({name,detail,date:'19 Jan',...extra});if(!db.online)db.queue++}
