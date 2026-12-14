
function overview(){
 const old=st.period!==month
 const dueNow=old?0:unpaid(),income=periodIncome(st.period),count=old?45:active().length,paid=old?count:count-outstanding().length
 const status=db.online?tag('Synced','good','Check'):tag('Offline','warn','CloudOff')
 const chart=(a,i,l,n,data)=>btn(a,`<div class="inline">${ico(i,17)}${l}</div>`+amount(n,true)+plot(a,data),'card chart')
 const headerHome=`<div class="head"><h1>Diamond House</h1>${round('account','UserRound','Manager account')}</div>`
 const hero=card(`<div class="spread">${btn('months',esc(st.period)+ico('ChevronDown',16),'inline')}${btn('sync',status)}</div><div class="stack">${amount(income)}<span class="sub">Rent collected</span></div>`+cta('pick','Record payment','Plus'),'hero')
 const metrics=grid(stat('rooms:Vacant','DoorClosed',vacant().length,'Vacant rooms')+stat('repairs:Open','Wrench',db.jobs.filter(j=>j.status!=='Complete').length,'Open repairs'))
 const statusCard=btn(old?'monthly':'status',`<div class="spread sub"><span>Rent status</span><span>${paid} of ${count} ${ico('ChevronRight',15)}</span></div>${gauge(paid,count)}`,'card rent')
 const charts=grid(chart(old?'monthly':'due','Clock','Payments due',dueNow,[10500000,9060000,8240000,6500000,6060000,3520000,dueNow])+chart(old?'monthlyExp':'expenses','ChartNoAxesColumn','Expenses',monthExpenses(st.period),old?[40,50,55,30,45,80,50,65,65]:db.expenses.slice(0,9).reverse().map(e=>e.n)))
 return page(headerHome+hero+metrics+statusCard+charts+btn('reminders',ico('Bell')+'<span class="grow">Reminders</span>'+ico('ChevronRight',17),'card remind'),'', 'home','home')
}
function payForm(){
 const t=person()
 return page(header()+title('Record payment',`${t.name}   ·   ${t.room}`)+card(`<span class="sub">Amount received</span><div class="amountWrap"><input class="amountField" inputmode="numeric" aria-label="Amount received" name="n" maxlength="13" value="${st.n?fmt(st.n):''}" placeholder="0" style="width:${Math.max(2,(st.n?fmt(st.n):'').length*.58)}em"><span class="sub">RWF</span></div><div class="trio">${['Cash','MoMo','Bank'].map((m,j)=>pill('method:'+m,m,['Coins','Smartphone','Landmark'][j],m===st.method)).join('')}</div>`)+list(field('date','Date',st.date,'date','CalendarDays')+field('alloc','Apply to',st.alloc,['Oldest unpaid',month,'February 2027'],'Layers')+field('ref','Reference',st.ref,'text','Tag','Optional'))+`<div id="after">${afterPay()}</div>`+(st.alloc=='February 2027'||st.n>due(t)?note('Payments allocated ahead of the current balance remain as advance credit.'):'') ,slip+cta('savePay','Save payment','Save'))
}
function afterPay(){
 const t=person(),next=bal(t)-(st.alloc==='February 2027'?0:st.n)
 const advance=Math.max(-next,0)+credit(t)-Math.max(-bal(t),0)+(st.alloc==='February 2027'?st.n:0)
 return card(sum('Balance due',fmt(due(t))+' RWF')+line+sum('After payment',fmt(Math.max(0,next))+' RWF',true)+(advance?sum('Advance credit',fmt(advance)+' RWF'):''))
}
function moneyView(r){
 const t=person(),p=receipt(),who=person(p.tid)
 switch(r){
 case 'home':return overview()
 case 'months':return page(header()+title('Statement period')+list([month,monthName(-1),monthName(-2)].map(m=>row('period:'+m,'Calendar',m,m===month?'Current month':'Closed statement',fmt(periodIncome(m))+' RWF',m===st.period?'Selected':'')).join(''))+note('Totals show when each payment was received. New entries use January 2027.'),cta('monthTotals','Compare months','ChartNoAxesColumn'))
 case 'monthly':case 'monthlyExp':{
  const m=st.period===month?monthName(-1):st.period
  const n=periodIncome(m),exp=monthExpenses(m)
  return page(header()+title('Closed statement',m)+card(sum('Payments received',fmt(n)+' RWF')+sum('Rent covered',fmt(monthReport('Rent covered').find(x=>x.m===m).n)+' RWF')+sum('Payments due','0 RWF')+sum('Expenses',fmt(exp)+' RWF')+line+sum('Net cash flow',fmt(n-exp)+' RWF',true))+list(row('viewMonth:'+m,'CalendarDays','See who paid')+row('monthTotals','ChartNoAxesColumn','Compare months')+row('period:'+month,'CalendarDays','Return to January 2027')))
 }
 case 'status':return page(header()+title('Rent status',month)+card(`<div class="spread"><h2>${active().length-outstanding().length} of ${active().length} paid</h2>${tag(outstanding().length+' due')}</div>`+gauge(active().length-outstanding().length,active().length))+opts(['All','Paid','Partial','Unpaid'],st.filter,'filter')+list(active().filter(x=>st.filter==='All'||(due(x)?payments(x).length?'Partial':'Unpaid':'Paid')===st.filter).map(personRow).join('')),cta('reminders','Prepare reminders','Bell'))
 case 'due':return page(header()+title('Payments due',month)+card(`<span class="sub">${outstanding().length} tenants with a balance</span>`+amount(unpaid())+plot('due',[10500000,9760000,8640000,7900000,4500000,unpaid()]))+label('Outstanding balances')+list(outstanding().map(personRow).join('')),cta('reminders','Prepare reminders','Bell'))
 case 'finance':return page(header(round('receipts','ReceiptText','Receipts'))+'<div class="title illustrated"><h1>Money</h1>'+btn('monthTotals',month+' '+ico('ChevronDown',15),'inline sub','Compare months')+cloud+'</div>'+card(`<span class="sub">Rent collected</span>${amount(collected())}`+sum('Outstanding',fmt(unpaid())+' RWF')+sum('Expenses',fmt(total(db.expenses))+' RWF')+cta('pick','Record payment','Plus'))+grid(stat('payments','Wallet',db.payments.filter(p=>!p.reversed).length,'Payments')+stat('expenses','ChartNoAxesColumn',short(total(db.expenses)),'Expenses'))+label('Recent payments','View all','payments')+list(db.payments.slice().sort(orderByDate).slice(0,3).map(payRow).join('')),'','finance','compact')
 case 'receipts':case 'tenantReceipts':
 return page(header()+title('Receipts',r==='tenantReceipts'?t.name:'All months')+search('Search name or receipt')+list(cashEntries().sort(orderByDate).filter(p=>r!=='tenantReceipts'||p.tid===t.id).map(x=>row('receipt:'+x.id,'ReceiptText',number(x)+' · '+paymentName(x),dateText(x.date),fmt(x.n),x.reversed?'Reversed':x.method)).join('')),cta('pick','Record payment','Plus'))
 case 'pay':return payForm()
 case 'success':return page(header()+`<div class="spacer"></div>`+card(`<div class="circle good">${ico('Check')}</div><h1>Payment saved</h1>${amount(p.n)}<div class="sub">${esc(who.name)} · ${esc(who.room)}</div>${tag(db.online?'Synced':'Waiting to sync',db.online?'good':'warn')}`,'focus')+card(receiptPeriods(p)+sum('Method',p.method)+sum('Remaining balance',fmt(due(who))+' RWF')+sum('Advance credit',fmt(credit(who))+' RWF'))+`<div class="spacer"></div>`,cta('receipt:'+p.id,'View receipt','ReceiptText')+cta('home','Done','','alt'))
 case 'receipt':return page(header(p.closed?'':round('reverse','Undo2','Reverse payment'))+title('Receipt')+card(`<div class="spread"><h3 class="brand">${ico('Diamond')}Diamond House</h3>${tag(p.reversed?'Reversed':'Paid',p.reversed?'warn':'good')}</div><div class="sub">${number(p)} · ${dateText(p.date)}</div>`+amount(p.n)+'<div class="dashed"></div>'+sum('Tenant',paymentName(p))+sum('Room',paymentRoom(p))+sum('Payment method',p.method)+receiptPeriods(p)+sum('Reference',p.ref||'—')+line+(p.closed?sum('Statement','Closed'):sum('Current balance',fmt(due(who))+' RWF'))+'<p class="notice">Sample receipt · Preview only</p>','ticket')+note(p.closed?'This receipt belongs to a closed sample month.':p.reversed?'The original entry remains available in Activity history.':'Only the manager can reverse a payment.'),cta('copyReceipt','Copy receipt','Copy')+(p.reversed||p.closed?'':cta('reverse','Reverse payment','Undo2','alt')))
 case 'reverse':return page(header()+title('Reverse payment',number(p))+card(sum('Tenant',who.name)+sum('Payment',fmt(p.n)+' RWF')+sum('Current balance',fmt(due(who))+' RWF')+line+sum('After reversal',fmt(Math.max(0,bal(who)+applied(p,who)))+' RWF',true))+list(field('reason','Reason','Wrong tenant',['Wrong tenant','Duplicate','Incorrect amount','Other'],'Undo2'))+note('This keeps the original receipt and records a correction. No money will move.'),cta('doReverse','Confirm reversal','Undo2','danger')+cta('back','Cancel','','alt'))
 }
}
