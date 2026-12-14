create table public.account_openings (
 user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
 source_id uuid not null,
 opening_date date not null,
 opening_cents bigint not null check(opening_cents between -99999999999 and 99999999999),
 primary key(user_id,source_id),
 foreign key(user_id,source_id) references public.payment_sources(user_id,id) on delete cascade
);
create table public.account_transfers (
 id uuid primary key,
 user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
 from_id uuid not null, to_id uuid not null,
 amount_cents bigint not null check(amount_cents between 1 and 99999999999),
 occurred_on date not null,
 description text not null default '' check(char_length(description)<=120),
 check(from_id<>to_id),
 foreign key(user_id,from_id) references public.account_openings(user_id,source_id) on delete cascade,
 foreign key(user_id,to_id) references public.account_openings(user_id,source_id) on delete cascade
);
create index account_transfers_from_idx on public.account_transfers(user_id,from_id,occurred_on);
create index account_transfers_to_idx on public.account_transfers(user_id,to_id,occurred_on);
alter table public.account_openings enable row level security;
alter table public.account_transfers enable row level security;
revoke all on public.account_openings,public.account_transfers from public,anon,authenticated;
grant select,insert,update on public.account_openings to authenticated;
grant select,insert,delete on public.account_transfers to authenticated;
create policy openings_read on public.account_openings for select to authenticated using ((select auth.uid())=user_id);
create policy openings_insert on public.account_openings for insert to authenticated with check ((select auth.uid())=user_id and exists(select 1 from public.payment_sources s where s.user_id=account_openings.user_id and s.id=account_openings.source_id and s.kind in ('bank','cash')));
create policy openings_update on public.account_openings for update to authenticated using ((select auth.uid())=user_id) with check ((select auth.uid())=user_id and exists(select 1 from public.payment_sources s where s.user_id=account_openings.user_id and s.id=account_openings.source_id and s.kind in ('bank','cash')));
create policy transfers_read on public.account_transfers for select to authenticated using ((select auth.uid())=user_id);
create policy transfers_delete on public.account_transfers for delete to authenticated using ((select auth.uid())=user_id);
create policy transfers_insert on public.account_transfers for insert to authenticated with check (
 (select auth.uid())=user_id and exists(select 1 from public.account_openings a join public.payment_sources s on s.user_id=a.user_id and s.id=a.source_id where a.user_id=account_transfers.user_id and a.source_id=account_transfers.from_id and a.opening_date<=account_transfers.occurred_on and s.kind in ('bank','cash') and not s.archived)
 and exists(select 1 from public.account_openings a join public.payment_sources s on s.user_id=a.user_id and s.id=a.source_id where a.user_id=account_transfers.user_id and a.source_id=account_transfers.to_id and a.opening_date<=account_transfers.occurred_on and s.kind in ('bank','cash') and not s.archived)
);
create function public.account_position(p_as_of date)
returns jsonb language plpgsql stable security invoker set search_path='' as $$
declare uid uuid:=auth.uid(); result jsonb;
begin
 if uid is null then raise exception 'Authentication required' using errcode='42501'; end if;
 if p_as_of is null or p_as_of not between date '1900-01-01' and date '2100-12-31' then raise exception 'Invalid date' using errcode='22023'; end if;
 with accounts as (
 select s.id,s.name,s.archived,s.kind,o.opening_date,o.opening_cents,
 case when o.opening_date<=p_as_of then o.opening_cents+
 coalesce((select sum(case when t.kind='income' then t.amount_cents else -t.amount_cents end) from public.transactions t where t.user_id=uid and t.payment_source_id=s.id and t.status='settled' and t.occurred_on>=o.opening_date and t.occurred_on<=p_as_of),0)+
 coalesce((select sum(case when tr.to_id=s.id then tr.amount_cents else -tr.amount_cents end) from public.account_transfers tr where tr.user_id=uid and (tr.from_id=s.id or tr.to_id=s.id) and tr.occurred_on>=o.opening_date and tr.occurred_on<=p_as_of),0) else null end as balance
 from public.payment_sources s left join public.account_openings o on o.user_id=s.user_id and o.source_id=s.id where s.user_id=uid and s.kind in ('bank','cash')
 ), transfers as (
 select tr.id,tr.from_id,tr.to_id,tr.amount_cents,tr.occurred_on,tr.description,a.name as from_name,b.name as to_name
 from public.account_transfers tr join public.payment_sources a on a.user_id=tr.user_id and a.id=tr.from_id join public.payment_sources b on b.user_id=tr.user_id and b.id=tr.to_id
 where tr.user_id=uid and tr.occurred_on<=p_as_of order by tr.occurred_on desc,tr.id limit 100
 )
 select jsonb_build_object('as_of',p_as_of,'accounts',coalesce((select jsonb_agg(to_jsonb(a) order by a.name,a.id) from accounts a),'[]'::jsonb),'total',coalesce((select sum(balance) from accounts),0),'configured',(select count(balance) from accounts),'transfers',coalesce((select jsonb_agg(to_jsonb(t) order by t.occurred_on desc,t.id) from transfers t),'[]'::jsonb)) into result;
 return result;
end $$;
revoke all on function public.account_position(date) from public,anon,authenticated;
grant execute on function public.account_position(date) to authenticated;
