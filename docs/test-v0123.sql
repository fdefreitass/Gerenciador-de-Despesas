begin;
do $$ declare u uuid;c uuid:=gen_random_uuid();begin select id into u from auth.users limit 1;insert into public.payment_sources(id,user_id,name,kind,credit_limit_cents,closing_day,due_day) values(c,u,'[TESTE V123] cartão','credit_card',100000,20,31);perform set_config('request.jwt.claim.sub',u::text,true);perform set_config('test.card',c::text,true);end $$;
set local role authenticated;
do $$ declare c uuid:=current_setting('test.card')::uuid; k uuid:=gen_random_uuid(); s uuid:=gen_random_uuid(); d date;begin
 if public.card_first_due(date '2026-12-19',20,5)<>date '2027-01-05' or public.card_first_due(date '2026-12-20',20,5)<>date '2027-02-05' or public.card_first_due(date '2028-02-01',20,31)<>date '2028-02-29' then raise exception 'calendar error';end if;
 d:=public.create_card_purchase_v123(k,c,date '2026-02-19',3,10001,'[TESTE] série','Outros',date '2026-02-28',31);
 if d<>date '2026-02-28' then raise exception 'first due';end if;
 perform public.create_card_purchase_v123(k,c,date '2026-02-19',3,10001,'[TESTE] série','Outros',date '2026-02-28',31);
 if (select count(*) from public.transactions where series_id=k)<>3 or (select sum(amount_cents) from public.transactions where series_id=k)<>10001 or (select array_agg(occurred_on order by series_index) from public.transactions where series_id=k)<>array[date '2026-02-28',date '2026-03-31',date '2026-04-30'] then raise exception 'series error';end if;
 perform public.create_card_purchase_v123(s,c,date '2026-02-20',1,500,'[TESTE] única','Outros',date '2026-03-31',31);
 perform public.create_card_purchase_v123(s,c,date '2026-02-20',1,500,'[TESTE] única','Outros',date '2026-03-31',31);
 if (select count(*) from public.transactions where payment_source_id=c and series_id is null and purchase_on=date '2026-02-20' and occurred_on=date '2026-03-31' and status='planned')<>1 then raise exception 'single duplicate';end if;
 perform set_config('request.jwt.claim.sub',gen_random_uuid()::text,true);
 if exists(select 1 from public.card_purchase_requests where id=k) then raise exception 'RLS failed';end if;
end $$;
reset role;
rollback;