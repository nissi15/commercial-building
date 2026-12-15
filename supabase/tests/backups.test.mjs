// Tests the backup table and save_backup in a small Postgres that runs in Node. No Supabase account needed.
//   cd supabase/tests && npm i --no-save @electric-sql/pglite && node backups.test.mjs
import {PGlite} from '@electric-sql/pglite'; import fs from 'fs'; import assert from 'assert'
const db=new PGlite(); const A='00000000-0000-0000-0000-00000000000a',B='00000000-0000-0000-0000-00000000000b'
await db.exec(`create role anon; create role authenticated; create schema auth; create table auth.users(id uuid primary key);
insert into auth.users values('${A}'),('${B}');
create function auth.uid() returns uuid language sql stable as $$select nullif(current_setting('app.uid',true),'')::uuid$$;
grant usage on schema auth to anon,authenticated; grant execute on function auth.uid() to anon,authenticated;
alter default privileges in schema public grant all on tables to anon,authenticated; alter default privileges in schema public grant all on functions to anon,authenticated;`)
await db.exec(fs.readFileSync(new URL('../migrations/20261215000000_backups.sql',import.meta.url),'utf8'))
const as=async(role,uid,sql)=>{await db.exec(`reset role; select set_config('app.uid','${uid}',false); set role ${role}`);try{return (await db.query(sql)).rows}finally{await db.exec('reset role')}}
const save=(uid,exp,phone,keep=false)=>as('authenticated',uid,`select public.save_backup(${exp},'{"a":1}',1,2,'${phone}',${keep}) r`).then(r=>Number(r[0].r))
const bad=async(p,m)=>{try{await p}catch(e){assert.match(e.message,m);return} assert.fail('allowed '+m)}
const revs=uid=>as('authenticated',uid,'select revision from public.backups order by revision').then(r=>r.map(x=>Number(x.revision)))
assert.equal(await save(A,0,'p1'),1); assert.equal(await save(A,1,'p1'),2); assert.deepEqual(await revs(A),[2])
await bad(save(A,1,'p2'),/CHANGED_ELSEWHERE/); await bad(save(A,0,'p2'),/CHANGED_ELSEWHERE/); await bad(save(A,'null','p2'),/CHANGED_ELSEWHERE/)
assert.equal(await save(A,2,'p2'),3); assert.deepEqual(await revs(A),[2,3]) // the other phone's copy survives
assert.equal(await save(A,3,'p2',true),4); assert.equal(await save(A,4,'p2'),5); assert.equal(await save(A,5,'p2'),6); assert.deepEqual(await revs(A),[2,4,6])
assert.deepEqual(await revs(B),[]); assert.equal(await save(B,0,'x'),1)
await bad(as('authenticated','','select public.save_backup(0,\'{}\',0,0,\'x\',false)'),/NOT_SIGNED_IN/)
await bad(as('anon','','select * from public.backups'),/permission denied/); await bad(as('anon',A,"select public.save_backup(6,'{}',0,0,'x',false)"),/permission denied/)
for(const q of["delete from public.backups","update public.backups set tenants=0","insert into public.backups values('"+A+"',99,now(),'x',false,0,0,'{}')","truncate public.backups"]) await bad(as('authenticated',A,q),/permission denied/)
await db.exec(`delete from public.backups where owner='${A}'; insert into public.backups select '${A}',g,now()-((200-g)||' days')::interval,'p1',false,1,1,'{}' from generate_series(1,200) g where g<200`)
assert.equal(await save(A,199,'p1'),200); const n=(await revs(A)).length; assert.ok(n>=61&&n<=68,'kept '+n); console.log('all passed; kept',n,'of 200 days')
