-- V0.12.5: manually valued assets and external debts, plus dated portfolio snapshots.
create table public.wealth_items(
 id uuid primary key default gen_random_uuid(),user_id uuid not null references auth.users(id) on delete cascade,
 kind text not null check(kind in ('asset','investment','debt')),
 name text not null check(char_length(btrim(name)) between 1 and 80),
 value_cents bigint not null check(value_cents between 0 and 99999999999),
 archived boolean not null default false
);
create index wealth_items_owner on public.wealth_items(user_id);
create table public.wealth_snapshots(
 user_id uuid not null references auth.users(id) on delete cascade,
 snapshot_on date not null,assets bigint not null check(assets>=0),liabilities bigint not null check(liabilities>=0),
 cash_assets bigint not null check(cash_assets>=0),overdraft bigint not null check(overdraft>=0),
 card_debt bigint not null check(card_debt>=0),configured integer not null check(configured>=0),account_count integer not null check(account_count>=configured),
 primary key(user_id,snapshot_on)
);
alter table public.wealth_items enable row level security;
alter table public.wealth_snapshots enable row level security;
revoke all on public.wealth_items,public.wealth_snapshots from public,anon,authenticated;
grant select,insert on public.wealth_items,public.wealth_snapshots to authenticated;
grant update(name,value_cents,archived) on public.wealth_items to authenticated;
grant update(assets,liabilities,cash_assets,overdraft,card_debt,configured,account_count) on public.wealth_snapshots to authenticated;
create policy wealth_items_read on public.wealth_items for select to authenticated using ((select auth.uid())=user_id);
create policy wealth_items_insert on public.wealth_items for insert to authenticated with check ((select auth.uid())=user_id);
create policy wealth_items_update on public.wealth_items for update to authenticated using ((select auth.uid())=user_id) with check ((select auth.uid())=user_id);
create policy wealth_snapshots_read on public.wealth_snapshots for select to authenticated using ((select auth.uid())=user_id);
create policy wealth_snapshots_insert on public.wealth_snapshots for insert to authenticated with check ((select auth.uid())=user_id and snapshot_on=(now() at time zone 'America/Sao_Paulo')::date);
create policy wealth_snapshots_update on public.wealth_snapshots for update to authenticated using ((select auth.uid())=user_id and snapshot_on=(now() at time zone 'America/Sao_Paulo')::date) with check ((select auth.uid())=user_id and snapshot_on=(now() at time zone 'America/Sao_Paulo')::date);
create function public.wealth_overview_v125() returns jsonb language plpgsql stable security invoker set search_path='' as $$
declare uid uuid:=auth.uid(); today date:=(now() at time zone 'America/Sao_Paulo')::date; pos jsonb; cash_assets bigint; overdraft bigint; card_debt bigint; manual_assets bigint; manual_debts bigint; items jsonb; history jsonb;
begin
 if uid is null then raise exception 'Authentication required' using errcode='42501'; end if;
 pos:=public.account_position(today);
 select coalesce(sum(greatest((a->>'balance')::bigint,0)),0)::bigint,coalesce(sum(greatest(-(a->>'balance')::bigint,0)),0)::bigint into cash_assets,overdraft from jsonb_array_elements(pos->'accounts') a where a->>'balance' is not null;
 -- Known incurred card expenses only. Legacy entries lacking purchase date count when due.
 select coalesce(sum(t.amount_cents-public.card_allocated_cents(t.id)),0)::bigint into card_debt from public.transactions t join public.payment_sources s on s.user_id=t.user_id and s.id=t.payment_source_id and s.kind='credit_card'
 where t.user_id=uid and t.kind='expense' and t.status='planned' and coalesce(t.purchase_on,t.occurred_on)<=today;
 select coalesce(sum(value_cents) filter(where kind in ('asset','investment') and not archived),0)::bigint,coalesce(sum(value_cents) filter(where kind='debt' and not archived),0)::bigint,coalesce(jsonb_agg(to_jsonb(w)-'user_id' order by kind,name,id),'[]'::jsonb) into manual_assets,manual_debts,items from public.wealth_items w where user_id=uid;
 select coalesce(jsonb_agg(to_jsonb(h)-'user_id' order by snapshot_on),'[]'::jsonb) into history from (select * from public.wealth_snapshots where user_id=uid order by snapshot_on desc limit 366) h;
 return jsonb_build_object('as_of',today,'cash_assets',cash_assets,'overdraft',overdraft,'card_debt',card_debt,'manual_assets',manual_assets,'manual_debts',manual_debts,'assets',cash_assets+manual_assets,'liabilities',overdraft+card_debt+manual_debts,'net',cash_assets+manual_assets-overdraft-card_debt-manual_debts,'configured',(pos->>'configured')::int,'account_count',jsonb_array_length(pos->'accounts'),'items',items,'history',history);
end $$;
create function public.save_wealth_snapshot_v125() returns jsonb language plpgsql security invoker set search_path='' as $$
declare uid uuid:=auth.uid(); v jsonb;
begin
 if uid is null then raise exception 'Authentication required' using errcode='42501'; end if;
 v:=public.wealth_overview_v125();
 insert into public.wealth_snapshots(user_id,snapshot_on,assets,liabilities,cash_assets,overdraft,card_debt,configured,account_count)
 values(uid,(v->>'as_of')::date,(v->>'assets')::bigint,(v->>'liabilities')::bigint,(v->>'cash_assets')::bigint,(v->>'overdraft')::bigint,(v->>'card_debt')::bigint,(v->>'configured')::int,(v->>'account_count')::int)
 on conflict(user_id,snapshot_on) do update set assets=excluded.assets,liabilities=excluded.liabilities,cash_assets=excluded.cash_assets,overdraft=excluded.overdraft,card_debt=excluded.card_debt,configured=excluded.configured,account_count=excluded.account_count;
 return public.wealth_overview_v125();
end $$;
revoke all on function public.wealth_overview_v125(),public.save_wealth_snapshot_v125() from public,anon,authenticated;
grant execute on function public.wealth_overview_v125(),public.save_wealth_snapshot_v125() to authenticated;
