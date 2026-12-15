-- V0.12.1: linked full invoice payments; no retrospective migration.
create table public.card_payments (
 id uuid primary key,
 user_id uuid not null references auth.users(id) on delete cascade,
 card_id uuid not null,
 account_id uuid not null,
 invoice_month date not null check(invoice_month=date_trunc('month',invoice_month)::date),
 paid_on date not null,
 amount_cents bigint not null check(amount_cents>0),
 created_at timestamptz not null default now(),
 unique(user_id,id),
 foreign key(user_id,card_id) references public.payment_sources(user_id,id),
 foreign key(user_id,account_id) references public.payment_sources(user_id,id),
 check(card_id<>account_id)
);
alter table public.card_payments enable row level security;
revoke all on public.card_payments from public,anon,authenticated;
grant select on public.card_payments to authenticated;
create policy card_payments_owner_read on public.card_payments for select to authenticated using ((select auth.uid())=user_id);
create index card_payments_account_date on public.card_payments(user_id,account_id,paid_on);
alter table public.transactions add column invoice_payment_id uuid;
alter table public.transactions add constraint invoice_payment_owner_fk foreign key(user_id,invoice_payment_id) references public.card_payments(user_id,id);
create index transactions_invoice_payment on public.transactions(invoice_payment_id) where invoice_payment_id is not null;
create function public.protect_invoice_payment() returns trigger language plpgsql security invoker set search_path='' as $$
begin
 if tg_op='INSERT' then
  if new.invoice_payment_id is not null and current_user in ('authenticated','anon') then raise exception 'Payment link is server-managed' using errcode='42501'; end if;
  return new;
 elsif tg_op='DELETE' then
  if old.invoice_payment_id is not null and current_user in ('authenticated','anon') then raise exception 'Linked payment must be preserved' using errcode='22023'; end if;
  return old;
 end if;
 if current_user in ('authenticated','anon') and (new.invoice_payment_id is distinct from old.invoice_payment_id or (old.invoice_payment_id is not null and (new.user_id,new.kind,new.amount_cents,new.payment_source_id,new.occurred_on,new.status) is distinct from (old.user_id,old.kind,old.amount_cents,old.payment_source_id,old.occurred_on,old.status))) then
  raise exception 'Linked payment must be preserved' using errcode='22023';
 end if;
 return new;
end $$;
revoke all on function public.protect_invoice_payment() from public,anon,authenticated;
create trigger protect_invoice_payment before insert or update or delete on public.transactions for each row execute function public.protect_invoice_payment();
create schema if not exists finance_private;
revoke all on schema finance_private from public,anon,authenticated;
grant usage on schema finance_private to authenticated;
create function finance_private.pay_invoice(p_id uuid,p_card uuid,p_account uuid,p_month date,p_paid_on date,p_expected bigint) returns bigint
language plpgsql security definer set search_path='' as $$
declare uid uuid:=auth.uid(); existing public.card_payments%rowtype; ids uuid[]; total bigint; changed integer;
begin
 if uid is null then raise exception 'Authentication required' using errcode='42501'; end if;
 if p_id is null or p_card is null or p_account is null or p_month is null or p_month<>date_trunc('month',p_month)::date or p_month not between date '1900-01-01' and date '2100-12-01' or p_expected is null or p_expected<=0 or p_paid_on is null or p_paid_on not between date '1900-01-01' and (now() at time zone 'America/Sao_Paulo')::date then raise exception 'Invalid payment' using errcode='22023'; end if;
 perform 1 from public.payment_sources where user_id=uid and id=p_card and kind='credit_card' for update;
 if not found then raise exception 'Card not found' using errcode='42501'; end if;
 select * into existing from public.card_payments where user_id=uid and id=p_id;
 if found then
  if (existing.card_id,existing.account_id,existing.invoice_month,existing.paid_on,existing.amount_cents) is distinct from (p_card,p_account,p_month,p_paid_on,p_expected) then raise exception 'Payment key already used' using errcode='22023'; end if;
  return existing.amount_cents;
 end if;
 perform 1 from public.payment_sources s join public.account_openings o on o.user_id=s.user_id and o.source_id=s.id where s.user_id=uid and s.id=p_account and s.kind in ('bank','cash') and not s.archived and o.opening_date<=p_paid_on for share of s,o;
 if not found then raise exception 'Invalid account or opening date' using errcode='22023'; end if;
 select array_agg(id),coalesce(sum(amount_cents),0)::bigint into ids,total from (
  select id,amount_cents from public.transactions where user_id=uid and payment_source_id=p_card and kind='expense' and status='planned' and invoice_payment_id is null and occurred_on>=p_month and occurred_on<(p_month+interval '1 month')::date order by id for update
 ) locked;
 if total<>p_expected then raise exception 'Invoice changed; refresh' using errcode='22023'; end if;
 insert into public.card_payments(id,user_id,card_id,account_id,invoice_month,paid_on,amount_cents) values(p_id,uid,p_card,p_account,p_month,p_paid_on,total);
 update public.transactions set status='settled',invoice_payment_id=p_id where user_id=uid and id=any(ids);
 get diagnostics changed=row_count;
 if changed<>cardinality(ids) then raise exception 'Payment changed' using errcode='22023'; end if;
 return total;
end $$;
revoke all on function finance_private.pay_invoice(uuid,uuid,uuid,date,date,bigint) from public,anon,authenticated;
grant execute on function finance_private.pay_invoice(uuid,uuid,uuid,date,date,bigint) to authenticated;
create function public.pay_card_invoice_v12(p_id uuid,p_card uuid,p_account uuid,p_month date,p_paid_on date,p_expected bigint) returns bigint language sql security invoker set search_path='' as $$ select finance_private.pay_invoice(p_id,p_card,p_account,p_month,p_paid_on,p_expected) $$;
revoke all on function public.pay_card_invoice_v12(uuid,uuid,uuid,date,date,bigint) from public,anon,authenticated;
grant execute on function public.pay_card_invoice_v12(uuid,uuid,uuid,date,date,bigint) to authenticated;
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
 coalesce((select sum(case when tr.to_id=s.id then tr.amount_cents else -tr.amount_cents end) from public.account_transfers tr where tr.user_id=uid and (tr.from_id=s.id or tr.to_id=s.id) and tr.occurred_on>=o.opening_date and tr.occurred_on<=p_as_of),0) - coalesce((select sum(cp.amount_cents) from public.card_payments cp where cp.user_id=uid and cp.account_id=s.id and cp.paid_on>=o.opening_date and cp.paid_on<=p_as_of),0) else null end as balance
 from public.payment_sources s left join public.account_openings o on o.user_id=s.user_id and o.source_id=s.id where s.user_id=uid and s.kind in ('bank','cash')
 ), transfers as (
 select tr.id,tr.from_id,tr.to_id,tr.amount_cents,tr.occurred_on,tr.description,a.name as from_name,b.name as to_name
 from public.account_transfers tr join public.payment_sources a on a.user_id=tr.user_id and a.id=tr.from_id join public.payment_sources b on b.user_id=tr.user_id and b.id=tr.to_id
 where tr.user_id=uid and tr.occurred_on<=p_as_of order by tr.occurred_on desc,tr.id limit 100
 )
 select jsonb_build_object('as_of',p_as_of,'accounts',coalesce((select jsonb_agg(to_jsonb(a) order by a.name,a.id) from accounts a),'[]'::jsonb),'total',coalesce((select sum(balance) from accounts),0),'configured',(select count(balance) from accounts),'card_payments',coalesce((select jsonb_agg(to_jsonb(cp) order by cp.paid_on desc,cp.id) from (select p.id,p.amount_cents,p.paid_on,p.invoice_month,a.name as account_name,c.name as card_name from public.card_payments p join public.payment_sources a on a.id=p.account_id and a.user_id=p.user_id join public.payment_sources c on c.id=p.card_id and c.user_id=p.user_id where p.user_id=uid and p.paid_on<=p_as_of order by p.paid_on desc,p.id limit 100) cp),'[]'::jsonb),'transfers',coalesce((select jsonb_agg(to_jsonb(t) order by t.occurred_on desc,t.id) from transfers t),'[]'::jsonb)) into result;
 return result;
end $function$
;
