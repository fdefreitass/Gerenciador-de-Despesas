alter table public.payment_sources add column credit_limit_cents bigint,
 add column closing_day integer, add column due_day integer,
 add constraint payment_sources_credit_config check (
 (credit_limit_cents is null and closing_day is null and due_day is null) or
 (kind='credit_card' and credit_limit_cents is not null and credit_limit_cents between 1 and 99999999999
 and closing_day is not null and closing_day between 1 and 31 and due_day is not null and due_day between 1 and 31)
 );
create function public.card_invoice_overview(p_month date)
returns jsonb language sql stable security invoker set search_path='' as $$
 select coalesce(jsonb_agg(to_jsonb(v) order by v.name,v.id),'[]'::jsonb)
 from (
 select s.id,s.name,s.archived,s.credit_limit_cents,s.closing_day,s.due_day,
 coalesce(sum(t.amount_cents) filter(where t.occurred_on>=p_month and t.occurred_on<(p_month+interval '1 month')::date),0)::bigint as month_total,
 coalesce(sum(t.amount_cents) filter(where t.status='planned' and t.occurred_on>=p_month and t.occurred_on<(p_month+interval '1 month')::date),0)::bigint as month_pending,
 coalesce(sum(t.amount_cents) filter(where t.status='settled' and t.occurred_on>=p_month and t.occurred_on<(p_month+interval '1 month')::date),0)::bigint as month_settled,
 coalesce(sum(t.amount_cents) filter(where t.status='planned'),0)::bigint as total_planned
 from public.payment_sources s left join public.transactions t on t.user_id=s.user_id and t.payment_source_id=s.id and t.kind='expense'
 where s.user_id=(select auth.uid()) and s.kind='credit_card' and p_month=date_trunc('month',p_month)::date
 group by s.id,s.name,s.archived,s.credit_limit_cents,s.closing_day,s.due_day
 ) v
$$;
create function public.settle_card_invoice(p_card uuid,p_month date,p_expected bigint)
returns bigint language plpgsql security invoker set search_path='' as $$
declare uid uuid:=auth.uid(); total bigint;
begin
 if uid is null or p_month is null or p_month<>date_trunc('month',p_month)::date or p_expected is null or p_expected<=0 then
 raise exception 'Invalid invoice request' using errcode='22023'; end if;
 if not exists(select 1 from public.payment_sources where id=p_card and user_id=uid and kind='credit_card') then raise exception 'Card not found' using errcode='42501'; end if;
 with changed as (
 update public.transactions set status='settled'
 where user_id=uid and payment_source_id=p_card and kind='expense' and status='planned'
 and occurred_on>=p_month and occurred_on<(p_month+interval '1 month')::date returning amount_cents
 ) select coalesce(sum(amount_cents),0)::bigint into total from changed;
 if total<>p_expected then raise exception 'Invoice changed; refresh before confirming' using errcode='22023'; end if;
 return total;
end $$;
revoke all on function public.card_invoice_overview(date) from public,anon,authenticated;
revoke all on function public.settle_card_invoice(uuid,date,bigint) from public,anon,authenticated;
grant execute on function public.card_invoice_overview(date) to authenticated;
grant execute on function public.settle_card_invoice(uuid,date,bigint) to authenticated;
