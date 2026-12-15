-- V0.12.6: editable goal contributions, optional notes and history, without cash movement.
alter table public.goal_contributions add column note text not null default '' check(char_length(note)<=160);
grant update(amount_cents,occurred_on,note) on public.goal_contributions to authenticated;
create policy goal_contributions_update on public.goal_contributions for update to authenticated using ((select auth.uid())=user_id) with check ((select auth.uid())=user_id);
create index if not exists goal_contributions_history_idx on public.goal_contributions(user_id,goal_id,occurred_on desc,id);
create function public.validate_goal_contribution_v126() returns trigger language plpgsql security invoker set search_path='' as $$
begin
 if tg_op='UPDATE' then
  if new.occurred_on is not distinct from old.occurred_on then return new; end if;
 end if;
 if new.occurred_on is null or new.occurred_on not between date '1900-01-01' and (now() at time zone 'America/Sao_Paulo')::date then raise exception 'Invalid contribution date' using errcode='22023'; end if;
 return new;
end $$;
revoke all on function public.validate_goal_contribution_v126() from public,anon,authenticated;
create trigger goal_contribution_date_v126 before insert or update on public.goal_contributions for each row execute function public.validate_goal_contribution_v126();
create function public.goal_history_v126(p_goal uuid,p_offset integer default 0) returns jsonb language plpgsql stable security invoker set search_path='' as $$
declare uid uuid:=auth.uid(); result jsonb;
begin
 if uid is null or not exists(select 1 from public.savings_goals where user_id=uid and id=p_goal) then raise exception 'Goal not found' using errcode='42501'; end if;
 if p_offset is null or p_offset<0 or p_offset>1000000 then raise exception 'Invalid offset' using errcode='22023'; end if;
 select jsonb_build_object('total',(select count(*) from public.goal_contributions where user_id=uid and goal_id=p_goal),'saved',(select coalesce(sum(amount_cents),0) from public.goal_contributions where user_id=uid and goal_id=p_goal),'rows',coalesce((select jsonb_agg(to_jsonb(c) order by occurred_on desc,id) from (select id,amount_cents,occurred_on,note from public.goal_contributions where user_id=uid and goal_id=p_goal order by occurred_on desc,id offset p_offset limit 50) c),'[]'::jsonb)) into result;
 return result;
end $$;
revoke all on function public.goal_history_v126(uuid,integer) from public,anon,authenticated;
grant execute on function public.goal_history_v126(uuid,integer) to authenticated;
