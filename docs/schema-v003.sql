create table public.transaction_series (
 id uuid not null,
 user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
 mode text not null check (mode in ('installment','recurring')),
 entry_count integer not null check (entry_count between 2 and 60),
 amount_cents bigint not null check (amount_cents between 1 and 99999999999),
 first_date date not null,
 created_at timestamptz not null default now(),
 primary key(user_id,id)
);
alter table public.transaction_series enable row level security;
revoke all on public.transaction_series from public, anon, authenticated;
grant select,insert on public.transaction_series to authenticated;
create policy series_select on public.transaction_series for select to authenticated using ((select auth.uid())=user_id);
create policy series_insert on public.transaction_series for insert to authenticated with check ((select auth.uid())=user_id);
alter table public.transactions add column series_id uuid, add column series_index integer, add column series_count integer, add column series_mode text,
 add constraint transaction_series_owner_fk foreign key(user_id,series_id) references public.transaction_series(user_id,id) on delete no action,
 add constraint transaction_series_shape check (
 (series_id is null and series_index is null and series_count is null and series_mode is null) or
 (series_id is not null and series_index is not null and series_count is not null and series_mode is not null and series_index between 1 and series_count and series_count between 2 and 60 and series_mode in ('installment','recurring'))
 );
create unique index transaction_series_position_idx on public.transactions(user_id,series_id,series_index) where series_id is not null;
create or replace function public.create_transaction_series(p_id uuid,p_mode text,p_count integer,p_amount_cents bigint,p_kind text,p_description text,p_category text,p_first_date date,p_source_id uuid)
returns integer language plpgsql security invoker set search_path='' as $$
declare uid uuid:=auth.uid(); inserted integer; existing public.transaction_series%rowtype;
begin
 if uid is null then raise exception 'Authentication required' using errcode='42501'; end if;
 if p_id is null or p_mode is null or p_mode not in ('installment','recurring') or p_count is null or p_count not between 2 and 60
 or p_amount_cents is null or p_amount_cents not between 1 and 99999999999 or (p_mode='installment' and p_amount_cents<p_count)
 or p_kind is null or p_kind not in ('income','expense') or (p_mode='installment' and p_kind<>'expense')
 or p_description is null or char_length(btrim(p_description)) not between 1 and 120 or p_category is null or char_length(btrim(p_category)) not between 1 and 60
 or p_first_date is null or p_first_date not between date '1900-01-01' and date '2100-12-31' then raise exception 'Invalid series parameters' using errcode='22023'; end if;
 if p_source_id is not null and not exists(select 1 from public.payment_sources where user_id=uid and id=p_source_id and not archived) then raise exception 'Invalid payment source' using errcode='22023'; end if;
 insert into public.transaction_series(id,user_id,mode,entry_count,amount_cents,first_date) values(p_id,uid,p_mode,p_count,p_amount_cents,p_first_date) on conflict(user_id,id) do nothing;
 get diagnostics inserted=row_count;
 if inserted=0 then
  select * into existing from public.transaction_series where user_id=uid and id=p_id;
  if existing.mode<>p_mode or existing.entry_count<>p_count or existing.amount_cents<>p_amount_cents or existing.first_date<>p_first_date then raise exception 'Request identifier already used' using errcode='22023'; end if;
  return 0;
 end if;
 insert into public.transactions(user_id,kind,description,category,amount_cents,occurred_on,payment_source_id,status,series_id,series_index,series_count,series_mode)
 select uid,p_kind,btrim(p_description),btrim(p_category),
 case when p_mode='installment' then p_amount_cents/p_count + case when i<=p_amount_cents%p_count then 1 else 0 end else p_amount_cents end,
 (p_first_date+make_interval(months=>i-1))::date,p_source_id,'planned',p_id,i,p_count,p_mode from generate_series(1,p_count) as i;
 return p_count;
end $$;
revoke all on function public.create_transaction_series(uuid,text,integer,bigint,text,text,text,date,uuid) from public,anon,authenticated;
grant execute on function public.create_transaction_series(uuid,text,integer,bigint,text,text,text,date,uuid) to authenticated;
