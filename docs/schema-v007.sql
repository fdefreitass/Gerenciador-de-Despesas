create function public.financial_report(p_start date,p_months integer)
returns jsonb language plpgsql stable security invoker set search_path='' as $$
declare uid uuid:=auth.uid(); finish date; prior date; monthly jsonb; groups jsonb; totals jsonb;
begin
 if uid is null then raise exception 'Authentication required' using errcode='42501'; end if;
 if p_start is null or p_start<>date_trunc('month',p_start)::date or p_start not between date '1900-01-01' and date '2100-12-01' or p_months is null or p_months not in (1,12) then raise exception 'Invalid report period' using errcode='22023'; end if;
 finish:=(p_start+make_interval(months=>p_months))::date;
 prior:=(p_start-make_interval(months=>p_months))::date;
 monthly:=public.monthly_financial_projection(p_start,p_months);
 select jsonb_build_object('income',coalesce(sum(amount_cents) filter(where kind='income'),0)::bigint,
 'expense',coalesce(sum(amount_cents) filter(where kind='expense'),0)::bigint,
 'settled_income',coalesce(sum(amount_cents) filter(where kind='income' and status='settled'),0)::bigint,
 'settled_expense',coalesce(sum(amount_cents) filter(where kind='expense' and status='settled'),0)::bigint,
 'entries',count(*)) into totals from public.transactions where user_id=uid and occurred_on>=p_start and occurred_on<finish;
 select coalesce(jsonb_agg(to_jsonb(c) order by c.current_cents desc,c.category),'[]'::jsonb) into groups from (
 select category,
 coalesce(sum(amount_cents) filter(where occurred_on>=p_start),0)::bigint as current_cents,
 coalesce(sum(amount_cents) filter(where occurred_on>=p_start and status='settled'),0)::bigint as settled_cents,
 coalesce(sum(amount_cents) filter(where occurred_on<p_start),0)::bigint as prior_cents
 from public.transactions where user_id=uid and kind='expense' and occurred_on>=prior and occurred_on<finish group by category
 ) c;
 return jsonb_build_object('start',p_start,'end_exclusive',finish,'prior_start',prior,'months',monthly,'categories',groups,'totals',totals);
end $$;
revoke all on function public.financial_report(date,integer) from public,anon,authenticated;
grant execute on function public.financial_report(date,integer) to authenticated;
