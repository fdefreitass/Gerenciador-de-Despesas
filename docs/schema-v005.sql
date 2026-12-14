create function public.monthly_financial_projection(p_start date,p_months integer)
returns jsonb language plpgsql stable security invoker set search_path='' as $$
declare uid uuid:=auth.uid(); output jsonb;
begin
 if uid is null then raise exception 'Authentication required' using errcode='42501'; end if;
 if p_start is null or p_start<>date_trunc('month',p_start)::date or p_start not between date '1900-01-01' and date '2100-12-01' or p_months is null or p_months not between 1 and 12 then raise exception 'Invalid projection period' using errcode='22023'; end if;
 with months as (
 select (p_start+make_interval(months=>i))::date as month from generate_series(0,p_months-1) i
 ), totals as (
 select date_trunc('month',t.occurred_on)::date as month,
 coalesce(sum(t.amount_cents) filter(where t.kind='income'),0)::bigint as income,
 coalesce(sum(t.amount_cents) filter(where t.kind='expense'),0)::bigint as expense,
 coalesce(sum(t.amount_cents) filter(where t.kind='income' and t.status='settled'),0)::bigint as settled_income,
 coalesce(sum(t.amount_cents) filter(where t.kind='expense' and t.status='settled'),0)::bigint as settled_expense,
 count(*)::integer as entries
 from public.transactions t
 where t.user_id=uid and t.occurred_on>=p_start and t.occurred_on<(p_start+make_interval(months=>p_months))::date
 group by 1
 ), filled as (
 select m.month,coalesce(t.income,0) as income,coalesce(t.expense,0) as expense,coalesce(t.settled_income,0) as settled_income,coalesce(t.settled_expense,0) as settled_expense,coalesce(t.entries,0) as entries
 from months m left join totals t using(month)
 ), result as (
 select *,income-expense as projected,settled_income-settled_expense as realized,
 sum(income-expense) over(order by month)::bigint as cumulative
 from filled
 ) select jsonb_agg(to_jsonb(result) order by month) into output from result;
 return output;
end $$;
revoke all on function public.monthly_financial_projection(date,integer) from public,anon,authenticated;
grant execute on function public.monthly_financial_projection(date,integer) to authenticated;
