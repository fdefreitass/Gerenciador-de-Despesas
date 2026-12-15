-- V0.12.2: partial payments allocated to purchases; correction/void with retained audit history.
-- An expense becomes settled only when fully allocated. Voiding a payment corrects
-- the original date, not a real bank refund. Older unlinked settled rows stay untouched.
alter table public.card_payments add column voided_at timestamptz;
alter table public.card_payments add column expected_cents bigint;
update public.card_payments set expected_cents=amount_cents;
alter table public.card_payments alter column expected_cents set not null;
alter table public.card_payments add constraint card_payment_expected_check check(expected_cents>=amount_cents);
create table public.card_payment_allocations (
 user_id uuid not null,
 payment_id uuid not null,
 transaction_id uuid not null,
 amount_cents bigint not null check(amount_cents>0),
 primary key(payment_id,transaction_id),
 foreign key(user_id,payment_id) references public.card_payments(user_id,id) on delete cascade
);
-- No transaction FK: preserve audit history even if a fully voided purchase is later deleted.
alter table public.card_payment_allocations enable row level security;
revoke all on public.card_payment_allocations from public,anon,authenticated;
grant select on public.card_payment_allocations to authenticated;
create policy card_allocations_owner_read on public.card_payment_allocations for select to authenticated using ((select auth.uid())=user_id);
create index card_allocations_tx on public.card_payment_allocations(user_id,transaction_id);
insert into public.card_payment_allocations(user_id,payment_id,transaction_id,amount_cents)
select user_id,invoice_payment_id,id,amount_cents from public.transactions where invoice_payment_id is not null;
-- Calculate only the active allocations of a purchase. RLS applies to reads.
create function public.card_allocated_cents(p_tx uuid) returns bigint language sql stable security invoker set search_path='' as $$
 select coalesce(sum(a.amount_cents),0)::bigint from public.card_payment_allocations a join public.card_payments p on p.id=a.payment_id and p.user_id=a.user_id
 where a.user_id=(select auth.uid()) and a.transaction_id=p_tx and p.voided_at is null
$$;
revoke all on function public.card_allocated_cents(uuid) from public,anon,authenticated;
grant execute on function public.card_allocated_cents(uuid) to authenticated;
-- Preserve same response shape for existing clients; partial amounts reduce pending.
create or replace function public.card_invoice_overview(p_month date) returns jsonb language sql stable security invoker set search_path='' as $$
 select coalesce(jsonb_agg(to_jsonb(v) order by v.name,v.id),'[]'::jsonb) from (
 select s.id,s.name,s.archived,s.credit_limit_cents,s.closing_day,s.due_day,
 coalesce(sum(t.amount_cents) filter(where t.occurred_on>=p_month and t.occurred_on<(p_month+interval '1 month')::date),0)::bigint month_total,
 coalesce(sum(t.amount_cents-public.card_allocated_cents(t.id)) filter(where t.status='planned' and t.occurred_on>=p_month and t.occurred_on<(p_month+interval '1 month')::date),0)::bigint month_pending,
 coalesce(sum(case when t.status='settled' then t.amount_cents else public.card_allocated_cents(t.id) end) filter(where t.occurred_on>=p_month and t.occurred_on<(p_month+interval '1 month')::date),0)::bigint month_settled,
 coalesce(sum(t.amount_cents-public.card_allocated_cents(t.id)) filter(where t.status='planned'),0)::bigint total_planned
 from public.payment_sources s left join public.transactions t on t.user_id=s.user_id and t.payment_source_id=s.id and t.kind='expense'
 where s.user_id=(select auth.uid()) and s.kind='credit_card' and p_month=date_trunc('month',p_month)::date
 group by s.id,s.name,s.archived,s.credit_limit_cents,s.closing_day,s.due_day
 ) v
$$;
create function finance_private.pay_invoice_partial(p_id uuid,p_card uuid,p_account uuid,p_month date,p_paid_on date,p_expected bigint,p_amount bigint) returns bigint
language plpgsql security definer set search_path='' as $$
declare uid uuid:=auth.uid(); existing public.card_payments%rowtype; total bigint; remaining bigint; r record; take_amount bigint;
begin
 if uid is null then raise exception 'Authentication required' using errcode='42501'; end if;
 if p_id is null or p_card is null or p_account is null or p_month is null or p_month<>date_trunc('month',p_month)::date or p_month not between date '1900-01-01' and date '2100-12-01' or p_expected is null or p_amount is null or p_amount<=0 or p_amount>p_expected or p_paid_on is null or p_paid_on not between date '1900-01-01' and (now() at time zone 'America/Sao_Paulo')::date then raise exception 'Invalid payment' using errcode='22023'; end if;
 perform 1 from public.payment_sources where user_id=uid and id=p_card and kind='credit_card' for update;
 if not found then raise exception 'Card not found' using errcode='42501'; end if;
 select * into existing from public.card_payments where user_id=uid and id=p_id;
 if found then
  if (existing.card_id,existing.account_id,existing.invoice_month,existing.paid_on,existing.expected_cents,existing.amount_cents) is distinct from (p_card,p_account,p_month,p_paid_on,p_expected,p_amount) or existing.voided_at is not null then raise exception 'Payment key already used or voided' using errcode='22023'; end if;
  return existing.amount_cents;
 end if;
 perform 1 from public.payment_sources s join public.account_openings o on o.user_id=s.user_id and o.source_id=s.id where s.user_id=uid and s.id=p_account and s.kind in ('bank','cash') and not s.archived and o.opening_date<=p_paid_on for share of s,o;
 if not found then raise exception 'Invalid account or opening date' using errcode='22023'; end if;
 perform 1 from public.transactions where user_id=uid and payment_source_id=p_card and kind='expense' and status='planned' and occurred_on>=p_month and occurred_on<(p_month+interval '1 month')::date order by id for update;
 select coalesce(sum(t.amount_cents-public.card_allocated_cents(t.id)),0)::bigint into total from public.transactions t where t.user_id=uid and t.payment_source_id=p_card and t.kind='expense' and t.status='planned' and t.occurred_on>=p_month and t.occurred_on<(p_month+interval '1 month')::date;
 if total<>p_expected then raise exception 'Invoice changed; refresh' using errcode='22023'; end if;
 insert into public.card_payments(id,user_id,card_id,account_id,invoice_month,paid_on,amount_cents,expected_cents) values(p_id,uid,p_card,p_account,p_month,p_paid_on,p_amount,p_expected);
 remaining:=p_amount;
 for r in select t.id,t.amount_cents,public.card_allocated_cents(t.id) as already from public.transactions t where t.user_id=uid and t.payment_source_id=p_card and t.kind='expense' and t.status='planned' and t.occurred_on>=p_month and t.occurred_on<(p_month+interval '1 month')::date order by t.occurred_on,t.id for update of t loop
  exit when remaining=0;
  take_amount:=least(remaining,r.amount_cents-r.already);
  if take_amount<=0 then continue; end if;
  insert into public.card_payment_allocations(user_id,payment_id,transaction_id,amount_cents) values(uid,p_id,r.id,take_amount);
  update public.transactions set invoice_payment_id=p_id,status=case when r.already+take_amount=amount_cents then 'settled' else 'planned' end where user_id=uid and id=r.id;
  remaining:=remaining-take_amount;
 end loop;
 if remaining<>0 then raise exception 'Allocation failed' using errcode='22023'; end if;
 return p_amount;
end $$;
revoke all on function finance_private.pay_invoice_partial(uuid,uuid,uuid,date,date,bigint,bigint) from public,anon,authenticated;
grant execute on function finance_private.pay_invoice_partial(uuid,uuid,uuid,date,date,bigint,bigint) to authenticated;
create function public.pay_card_invoice_v122(p_id uuid,p_card uuid,p_account uuid,p_month date,p_paid_on date,p_expected bigint,p_amount bigint) returns bigint language sql security invoker set search_path='' as $$ select finance_private.pay_invoice_partial(p_id,p_card,p_account,p_month,p_paid_on,p_expected,p_amount) $$;
revoke all on function public.pay_card_invoice_v122(uuid,uuid,uuid,date,date,bigint,bigint) from public,anon,authenticated;
grant execute on function public.pay_card_invoice_v122(uuid,uuid,uuid,date,date,bigint,bigint) to authenticated;
create or replace function finance_private.pay_invoice(p_id uuid,p_card uuid,p_account uuid,p_month date,p_paid_on date,p_expected bigint) returns bigint language sql security definer set search_path='' as $$ select finance_private.pay_invoice_partial(p_id,p_card,p_account,p_month,p_paid_on,p_expected,p_expected) $$;
create function finance_private.void_invoice_payment(p_id uuid) returns bigint language plpgsql security definer set search_path='' as $$
declare uid uuid:=auth.uid(); p public.card_payments%rowtype; r record; paid bigint; link uuid;
begin
 if uid is null then raise exception 'Authentication required' using errcode='42501'; end if;
 select * into p from public.card_payments where user_id=uid and id=p_id;
 if not found then raise exception 'Payment not found' using errcode='42501'; end if;
 perform 1 from public.payment_sources where user_id=uid and id=p.card_id for update;
 select * into p from public.card_payments where user_id=uid and id=p_id for update;
 if p.voided_at is not null then return p.amount_cents; end if;
 perform 1 from public.transactions t join public.card_payment_allocations a on a.transaction_id=t.id and a.user_id=t.user_id where a.payment_id=p_id and t.user_id=uid order by t.id for update of t;
 update public.card_payments set voided_at=now() where user_id=uid and id=p_id;
 for r in select t.id,t.amount_cents from public.transactions t join public.card_payment_allocations a on a.transaction_id=t.id and a.user_id=t.user_id where a.payment_id=p_id and t.user_id=uid loop
  select coalesce(sum(a.amount_cents),0)::bigint,(array_agg(a.payment_id order by cp.created_at desc,cp.id desc))[1] into paid,link from public.card_payment_allocations a join public.card_payments cp on cp.id=a.payment_id and cp.user_id=a.user_id where a.user_id=uid and a.transaction_id=r.id and cp.voided_at is null;
  update public.transactions set status=case when paid=amount_cents then 'settled' else 'planned' end,invoice_payment_id=link where id=r.id and user_id=uid;
 end loop;
 return p.amount_cents;
end $$;
revoke all on function finance_private.void_invoice_payment(uuid) from public,anon,authenticated;
grant execute on function finance_private.void_invoice_payment(uuid) to authenticated;
create function public.void_card_payment_v122(p_id uuid) returns bigint language sql security invoker set search_path='' as $$ select finance_private.void_invoice_payment(p_id) $$;
revoke all on function public.void_card_payment_v122(uuid) from public,anon,authenticated;
grant execute on function public.void_card_payment_v122(uuid) to authenticated;
CREATE OR REPLACE FUNCTION public.account_position(p_as_of date)
 RETURNS jsonb
 LANGUAGE plpgsql
 STABLE
 SET search_path TO ''
AS $function$
declare uid uuid:=auth.uid(); result jsonb;
begin
 if uid is null then raise exception 'Authentication required' using errcode='42501'; end if;
 if p_as_of is null or p_as_of not between date '1900-01-01' and date '2100-12-31' then raise exception 'Invalid date' using errcode='22023'; end if;
 with accounts as (
 select s.id,s.name,s.archived,s.kind,o.opening_date,o.opening_cents,
 case when o.opening_date<=p_as_of then o.opening_cents+
 coalesce((select sum(case when t.kind='income' then t.amount_cents else -t.amount_cents end) from public.transactions t where t.user_id=uid and t.payment_source_id=s.id and t.status='settled' and t.occurred_on>=o.opening_date and t.occurred_on<=p_as_of),0)+
 coalesce((select sum(case when tr.to_id=s.id then tr.amount_cents else -tr.amount_cents end) from public.account_transfers tr where tr.user_id=uid and (tr.from_id=s.id or tr.to_id=s.id) and tr.occurred_on>=o.opening_date and tr.occurred_on<=p_as_of),0) - coalesce((select sum(cp.amount_cents) from public.card_payments cp where cp.user_id=uid and cp.account_id=s.id and cp.voided_at is null and cp.paid_on>=o.opening_date and cp.paid_on<=p_as_of),0) else null end as balance
 from public.payment_sources s left join public.account_openings o on o.user_id=s.user_id and o.source_id=s.id where s.user_id=uid and s.kind in ('bank','cash')
 ), transfers as (
 select tr.id,tr.from_id,tr.to_id,tr.amount_cents,tr.occurred_on,tr.description,a.name as from_name,b.name as to_name
 from public.account_transfers tr join public.payment_sources a on a.user_id=tr.user_id and a.id=tr.from_id join public.payment_sources b on b.user_id=tr.user_id and b.id=tr.to_id
 where tr.user_id=uid and tr.occurred_on<=p_as_of order by tr.occurred_on desc,tr.id limit 100
 )
 select jsonb_build_object('as_of',p_as_of,'accounts',coalesce((select jsonb_agg(to_jsonb(a) order by a.name,a.id) from accounts a),'[]'::jsonb),'total',coalesce((select sum(balance) from accounts),0),'configured',(select count(balance) from accounts),'card_payments',coalesce((select jsonb_agg(to_jsonb(cp) order by cp.paid_on desc,cp.id) from (select p.id,p.amount_cents,p.paid_on,p.invoice_month,p.voided_at,a.name as account_name,c.name as card_name from public.card_payments p join public.payment_sources a on a.id=p.account_id and a.user_id=p.user_id join public.payment_sources c on c.id=p.card_id and c.user_id=p.user_id where p.user_id=uid and p.paid_on<=p_as_of order by p.paid_on desc,p.id limit 100) cp),'[]'::jsonb),'transfers',coalesce((select jsonb_agg(to_jsonb(t) order by t.occurred_on desc,t.id) from transfers t),'[]'::jsonb)) into result;
 return result;
end $function$
;


CREATE OR REPLACE FUNCTION public.financial_alerts(p_today date, p_days integer DEFAULT 7)
 RETURNS jsonb
 LANGUAGE plpgsql
 STABLE
 SET search_path TO ''
AS $function$
declare uid uuid:=auth.uid(); base_month date; result jsonb;
begin
 if uid is null then raise exception 'Authentication required' using errcode='42501'; end if;
 if p_today is null or p_today not between date '1900-01-01' and date '2100-12-31' or p_days is null or p_days not in (3,7,15) then raise exception 'Invalid alert period' using errcode='22023'; end if;
 base_month:=date_trunc('month',p_today)::date;
 with pending as (
 select t.id,t.description,t.occurred_on,t.amount_cents-public.card_allocated_cents(t.id) as amount_cents,s.id as card_id,s.name as card_name
 from public.transactions t left join public.payment_sources s on s.id=t.payment_source_id and s.user_id=t.user_id and s.kind='credit_card'
 where t.user_id=uid and t.kind='expense' and t.status='planned' and t.occurred_on<=p_today+p_days
 ), bills as (
 select 'expense:'||id::text as id,case when occurred_on<p_today then 'overdue' else 'due' end as kind,
 case when occurred_on<p_today then 'critical' else 'warning' end as severity,description as title,occurred_on as due_date,amount_cents as amount,1::bigint as items
 from pending where card_id is null
 union all
 select 'card:'||card_id::text||':'||date_trunc('month',occurred_on)::date::text, 'card',
 case when min(occurred_on)<p_today then 'critical' else 'warning' end,card_name,min(occurred_on),sum(amount_cents)::bigint,count(*)
 from pending where card_id is not null group by card_id,card_name,date_trunc('month',occurred_on)::date
 ), budgets as (
 select 'budget:'||b.category||':'||base_month::text as id,'budget' as kind,
 case when sum(t.amount_cents)>b.limit_cents then 'critical' else 'warning' end as severity,
 b.category as title,base_month as due_date,sum(t.amount_cents)::bigint as amount, b.limit_cents as items
 from public.monthly_budgets b join public.transactions t on t.user_id=b.user_id and t.category=b.category and t.kind='expense' and t.occurred_on>=base_month and t.occurred_on<(base_month+interval '1 month')::date
 where b.user_id=uid and b.month=base_month group by b.category,b.limit_cents having sum(t.amount_cents)*5>=b.limit_cents*4
 ), projections as (
 select 'projection:'||(x->>'month') as id,'projection' as kind,'warning' as severity,'Resultado previsto negativo' as title,(x->>'month')::date as due_date,-(x->>'projected')::bigint as amount, (x->>'entries')::bigint as items
 from jsonb_array_elements(public.monthly_financial_projection(base_month,3)) x where (x->>'projected')::bigint<0
 ), alerts as (select * from bills union all select * from budgets union all select * from projections),
 ordered as (select *,case when severity='critical' then 0 else 1 end as priority from alerts order by priority,due_date,id limit 200)
 select jsonb_build_object('as_of',p_today,'days',p_days,'total',(select count(*) from alerts),'alerts',coalesce((select jsonb_agg(to_jsonb(o)-'priority' order by priority,due_date,id) from ordered o),'[]'::jsonb)) into result;
 return result;
end $function$
;
