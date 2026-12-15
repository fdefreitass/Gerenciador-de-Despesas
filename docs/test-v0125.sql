begin;
do $$ declare u uuid;a uuid:=gen_random_uuid();b uuid:=gen_random_uuid();c uuid:=gen_random_uuid();d date:=(now() at time zone 'America/Sao_Paulo')::date;begin
select id into u from auth.users limit 1;
insert into public.payment_sources(id,user_id,name,kind) values(a,u,'[TESTE] conta','bank'),(b,u,'[TESTE] negativa','bank'),(c,u,'[TESTE] cartão','credit_card');
insert into public.account_openings(user_id,source_id,opening_date,opening_cents) values(u,a,d,100000),(u,b,d,-5000);
insert into public.transactions(user_id,kind,description,category,amount_cents,occurred_on,purchase_on,payment_source_id,status) values(u,'expense','[TESTE] compra','Outros',20000,d+30,d,c,'planned');
perform set_config('request.jwt.claim.sub',u::text,true);
end $$;
set local role authenticated;
do $$ declare u uuid:=auth.uid();v jsonb;before_v jsonb;begin
before_v:=public.wealth_overview_v125();
insert into public.wealth_items(user_id,kind,name,value_cents) values(u,'asset','[TESTE] veículo',500000), (u,'investment','[TESTE] investimento',250000), (u,'debt','[TESTE] financiamento',150000);
v:=public.save_wealth_snapshot_v125();
if (v->>'cash_assets')::bigint<100000 or (v->>'overdraft')::bigint<5000 or (v->>'card_debt')::bigint<20000 then raise exception 'automatic values missing';end if;
if (v->>'net')::bigint-(before_v->>'net')::bigint<>600000 then raise exception 'net error';end if;
update public.wealth_items set value_cents=600000 where name='[TESTE] veículo';
v:=public.save_wealth_snapshot_v125();
if (v->>'net')::bigint-(before_v->>'net')::bigint<>700000 then raise exception 'update error';end if;
if (select count(*) from public.wealth_snapshots where snapshot_on=(now() at time zone 'America/Sao_Paulo')::date)<>1 then raise exception 'duplicate snapshot';end if;
update public.wealth_items set archived=true where name='[TESTE] financiamento';
v:=public.wealth_overview_v125();
if (v->>'net')::bigint-(before_v->>'net')::bigint<>850000 then raise exception 'archive error';end if;
perform set_config('request.jwt.claim.sub',gen_random_uuid()::text,true);
if exists(select 1 from public.wealth_items where name='[TESTE] veículo') or exists(select 1 from public.wealth_snapshots) then raise exception 'isolation error';end if;
end $$;
reset role;
rollback;