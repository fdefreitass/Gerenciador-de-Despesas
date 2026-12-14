create table public.monthly_budgets (
 user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
 month date not null check(month=date_trunc('month',month)::date),
 category text not null check(char_length(btrim(category)) between 1 and 60),
 limit_cents bigint not null check(limit_cents between 1 and 99999999999),
 primary key(user_id,month,category)
);
create table public.savings_goals (
 id uuid primary key default gen_random_uuid(),
 user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
 name text not null check(char_length(btrim(name)) between 1 and 80),
 target_cents bigint not null check(target_cents between 1 and 99999999999),
 due_date date,
 created_at timestamptz not null default now(),
 unique(user_id,id)
);
create table public.goal_contributions (
 id uuid primary key default gen_random_uuid(),
 user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
 goal_id uuid not null,
 amount_cents bigint not null check(amount_cents between 1 and 99999999999),
 occurred_on date not null default current_date,
 foreign key(user_id,goal_id) references public.savings_goals(user_id,id) on delete cascade
);
create index goal_contributions_owner_goal_idx on public.goal_contributions(user_id,goal_id);
alter table public.monthly_budgets enable row level security;
alter table public.savings_goals enable row level security;
alter table public.goal_contributions enable row level security;
revoke all on public.monthly_budgets,public.savings_goals,public.goal_contributions from public,anon,authenticated;
grant select,insert,update,delete on public.monthly_budgets,public.savings_goals to authenticated;
grant select,insert,delete on public.goal_contributions to authenticated;
create policy monthly_budgets_read on public.monthly_budgets for select to authenticated using ((select auth.uid())=user_id);
create policy monthly_budgets_insert on public.monthly_budgets for insert to authenticated with check ((select auth.uid())=user_id);
create policy monthly_budgets_delete on public.monthly_budgets for delete to authenticated using ((select auth.uid())=user_id);
create policy monthly_budgets_update on public.monthly_budgets for update to authenticated using ((select auth.uid())=user_id) with check ((select auth.uid())=user_id);
create policy savings_goals_read on public.savings_goals for select to authenticated using ((select auth.uid())=user_id);
create policy savings_goals_insert on public.savings_goals for insert to authenticated with check ((select auth.uid())=user_id);
create policy savings_goals_delete on public.savings_goals for delete to authenticated using ((select auth.uid())=user_id);
create policy savings_goals_update on public.savings_goals for update to authenticated using ((select auth.uid())=user_id) with check ((select auth.uid())=user_id);
create policy goal_contributions_read on public.goal_contributions for select to authenticated using ((select auth.uid())=user_id);
create policy goal_contributions_insert on public.goal_contributions for insert to authenticated with check ((select auth.uid())=user_id);
create policy goal_contributions_delete on public.goal_contributions for delete to authenticated using ((select auth.uid())=user_id);

create function public.planning_overview(p_month date)
returns jsonb language plpgsql stable security invoker set search_path='' as $$
declare uid uuid:=auth.uid(); output jsonb;
begin
 if uid is null then raise exception 'Authentication required' using errcode='42501'; end if;
 if p_month is null or p_month<>date_trunc('month',p_month)::date then raise exception 'Invalid month' using errcode='22023'; end if;
 select jsonb_build_object('budgets',coalesce((select jsonb_agg(to_jsonb(b) order by b.category) from (
 select m.category,m.limit_cents,
 coalesce(sum(t.amount_cents),0)::bigint as committed,
 coalesce(sum(t.amount_cents) filter(where t.status='settled'),0)::bigint as realized
 from public.monthly_budgets m left join public.transactions t on t.user_id=m.user_id and t.category=m.category and t.kind='expense' and t.occurred_on>=p_month and t.occurred_on<(p_month+interval '1 month')::date
 where m.user_id=uid and m.month=p_month group by m.category,m.limit_cents
 ) b),'[]'::jsonb),'goals',coalesce((select jsonb_agg(to_jsonb(g) order by g.name,g.id) from (
 select s.id,s.name,s.target_cents,s.due_date,coalesce(sum(c.amount_cents),0)::bigint as saved
 from public.savings_goals s left join public.goal_contributions c on c.user_id=s.user_id and c.goal_id=s.id
 where s.user_id=uid group by s.id,s.name,s.target_cents,s.due_date
 ) g),'[]'::jsonb)) into output;
 return output;
end $$;
revoke all on function public.planning_overview(date) from public,anon,authenticated;
grant execute on function public.planning_overview(date) to authenticated;
