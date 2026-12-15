begin;
do $$ declare u uuid;g uuid:=gen_random_uuid();c uuid:=gen_random_uuid();d uuid:=gen_random_uuid();begin
select id into u from auth.users limit 1;
perform set_config('request.jwt.claim.sub',u::text,true);
perform set_config('test.goal',g::text,true);perform set_config('test.c',c::text,true);perform set_config('test.d',d::text,true);
end $$;
set local role authenticated;
do $$ declare u uuid:=auth.uid();g uuid:=current_setting('test.goal')::uuid;c uuid:=current_setting('test.c')::uuid;d uuid:=current_setting('test.d')::uuid;v jsonb;begin
insert into public.savings_goals(id,user_id,name,target_cents) values(g,u,'[TESTE V126] Meta',100000);
insert into public.goal_contributions(id,user_id,goal_id,amount_cents,occurred_on,note) values(c,u,g,20000,date '2026-01-01','Primeira'),(d,u,g,30000,date '2026-01-02','Segunda');
v:=public.goal_history_v126(g,0);
if (v->>'total')::int<>2 or (v->>'saved')::bigint<>50000 or v->'rows'->0->>'note'<>'Segunda' then raise exception 'history error';end if;
update public.goal_contributions set amount_cents=25000,note='Corrigida' where id=c;
delete from public.goal_contributions where id=d;
v:=public.goal_history_v126(g,0);
if (v->>'saved')::bigint<>25000 or (v->>'total')::int<>1 then raise exception 'correction error';end if;
if (select (x->>'saved')::bigint from jsonb_array_elements(public.planning_overview(date '2026-01-01')->'goals') x where x->>'id'=g::text)<>25000 then raise exception 'planning mismatch';end if;
update public.savings_goals set target_cents=200000 where id=g;
if (select target_cents from public.savings_goals where id=g)<>200000 then raise exception 'target edit';end if;
begin update public.goal_contributions set occurred_on=date '2100-01-01' where id=c;raise exception 'Expected invalid date';exception when sqlstate '22023' then null;end;
perform set_config('request.jwt.claim.sub',gen_random_uuid()::text,true);
if exists(select 1 from public.goal_contributions where id=c) then raise exception 'isolation error';end if;
begin perform public.goal_history_v126(g,0);raise exception 'Expected forbidden';exception when sqlstate '42501' then null;end;
end $$;
reset role;
rollback;