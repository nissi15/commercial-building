
const recipients=()=>st.selection.map(i=>person(i)).filter(x=>!x.archived)
const personalize=t=>st.template.replace(/\{(name|room|balance)\}/g,(_,key)=>key==='balance'?fmt(due(t)):t[key])
const channelFor=t=>st.channels[t.id]||t.channel
function reminderView(r){
 const chosen=recipients(),t=chosen[st.cursor]||chosen[0]||person()
 const channel=channelFor(t)
 switch(r){
 case 'reminders':{
 const visible=st.filter==='Due'?outstanding():active()
 return page(header(round('template','Pencil','Edit template'))+title('Reminders',month)+search('Search tenant or room')+opts(['Due','All'],st.filter,'filter')+label(chosen.length+' selected',st.selection.length?'Clear':'Select all','selectAll')+list(visible.map(x=>btn('select:'+x.id,check(st.selection.includes(x.id))+stack(x.name,x.room+' · '+channelFor(x))+`<b>${fmt(due(x))}</b>`,'row')).join('')),sum('Combined balance',fmt(chosen.reduce((n,x)=>n+due(x),0))+' RWF')+cta('template','Prepare messages','ArrowRight'))
 }
 case 'template':return page(header()+title('Message template',chosen.length+' private messages')+card(`<h3>Reminder text</h3><textarea name="template" rows="5" aria-label="Message text">${esc(st.template)}</textarea><div class="inline">${['name','room','balance'].map(k=>pill('insert:'+k,'{'+k+'}')).join('')}</div>`)+label('Recipients','Edit','reminders')+list(chosen.map(x=>row('toggleChannel:'+x.id,'UserRound',x.name,x.room,channelFor(x))).join(''))+note('Tap a recipient to change their channel. Each message includes only that tenant’s details.'),cta('preview','Preview messages','MessageCircle'))
 case 'smsPreview':case 'preview':return page(header('',`${st.cursor+1} of ${chosen.length}`)+title('Message preview')+card(`<div class="spread">${stack(t.name,'Room '+t.room)}<b>${fmt(due(t))} RWF</b></div>`+opts(['WhatsApp','SMS'],channel,'channel')+`<div class="message">${esc(personalize(t))}</div>`+btn('template',ico('Pencil',16)+'Edit template','inline'))+note(channel==='SMS'?'SMS may use MTN airtime. Each tenant receives a separate message.':'Each tenant has a private chat. WhatsApp needs mobile data or Wi-Fi.')+note('Preview mode uses a simulated composer. No message will leave the app.'),cta('composer','Open '+channel+' preview','MessageSquare')+cta('next','Skip tenant','','alt'))
 case 'composer':return page(header()+title(channel+' preview')+card(stack(t.name,'Room '+t.room)+`<div class="message">${esc(personalize(t))}</div>`+btn('copyMessage',ico('Copy',16)+'Copy message','inline'))+note('No send action is connected in this demo. Opening a message does not confirm delivery.'),cta('next',st.cursor+1<chosen.length?'Next tenant':'Finish preview','ArrowRight'))
 case 'finished':return page(header()+'<div class="spacer"></div>'+card(`<div class="circle">${ico('Check')}</div><h1>Review complete</h1><p>${chosen.length} selected · No messages sent</p>`,'focus')+'<div class="spacer"></div>',cta('home','Return home','House'))
 }
}
