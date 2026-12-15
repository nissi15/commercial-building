-- Online backup for Diamond House.
-- Each row is a full copy of the building, sent by the app after a change.
-- Run this once in Supabase: SQL Editor > New query > paste > Run.

create table public.backups (
  owner     uuid        not null references auth.users (id) on delete cascade,
  revision  bigint      not null,
  saved_at  timestamptz not null default now(),
  -- A random name each phone gives itself, to tell two phones apart.
  device    text        not null,
  -- Taken just before going back to an older copy, so it is not replaced by later ones that day.
  keep      boolean     not null default false,
  tenants   integer     not null,
  payments  integer     not null,
  data      jsonb       not null,
  primary key (owner, revision)
);

-- The app can read its own copies. It can only add one through save_backup, and can never delete one.
alter table public.backups enable row level security;
revoke all on public.backups from anon, authenticated;
grant select on public.backups to authenticated;
create policy "Managers read their own copies" on public.backups
  for select to authenticated using (owner = (select auth.uid()));

-- Saves a copy and returns its revision. [expected] is the newest revision the phone knows about.
-- If another phone has saved since, nothing is written and the app asks the manager what to keep.
create function public.save_backup(
  expected bigint, contents jsonb, tenant_count integer, payment_count integer, phone text, keep_copy boolean
) returns bigint
language plpgsql security definer set search_path = '' as $$
declare
  me      uuid := auth.uid();
  newest  bigint;
  today   date := (now() at time zone 'Africa/Kigali')::date;
begin
  if me is null then raise exception 'NOT_SIGNED_IN'; end if;
  -- One save at a time for each manager.
  perform pg_advisory_xact_lock(hashtextextended(me::text, 0));
  select coalesce(max(revision), 0) into newest from public.backups where owner = me;
  if expected is distinct from newest then raise exception 'CHANGED_ELSEWHERE'; end if;

  insert into public.backups (owner, revision, device, keep, tenants, payments, data)
  values (me, newest + 1, phone, keep_copy, tenant_count, payment_count, contents);

  -- Keep the last copy of each day from each phone.
  delete from public.backups b
  where b.owner = me and b.revision <= newest and b.device = phone and not b.keep
    and (b.saved_at at time zone 'Africa/Kigali')::date = today;
  -- After 60 days, keep the last copy of each month.
  delete from public.backups b
  where b.owner = me and (b.saved_at at time zone 'Africa/Kigali')::date < today - 60
    and exists (
      select 1 from public.backups later
      where later.owner = me and later.revision > b.revision
        and date_trunc('month', later.saved_at at time zone 'Africa/Kigali') = date_trunc('month', b.saved_at at time zone 'Africa/Kigali')
    );
  return newest + 1;
end $$;

revoke all on function public.save_backup(bigint, jsonb, integer, integer, text, boolean) from public, anon;
grant execute on function public.save_backup(bigint, jsonb, integer, integer, text, boolean) to authenticated;
