create function public.financial_alerts(p_today date,p_days integer default 7)
returns jsonb language plpgsql stable security invoker set search_path='' as $$
declare uid uuid:=auth.uid(); base_month date; result jsonb;
begin
 if uid is null then raise exception 'Authentication required' using errcode='42501'; end if;
 if p_today is null or p_today not between date '1900-01-01' and date '2100-12-31' or p_days is null or p_days not in (3,7,15) then raise exception 'Invalid alert period' using errcode='22023'; end if;
 base_month:=date_trunc('month',p_today)::date;
 with pending as (
 select t.id,t.description,t.occurred_on,t.amount_cents,s.id as card_id,s.name as card_name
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
end $$;
revoke all on function public.financial_alerts(date,integer) from public,anon,authenticated;
grant execute on function public.financial_alerts(date,integer) to authenticated;
