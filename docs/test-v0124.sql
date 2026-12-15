begin;
do $$ declare u uuid;c uuid:=gen_random_uuid();begin select id into u from auth.users limit 1;insert into public.payment_sources(id,user_id,name,kind,credit_limit_cents,closing_day,due_day) values(c,u,'[TESTE V124] cartão','credit_card',100000,20,5);perform set_config('request.jwt.claim.sub',u::text,true);perform set_config('test.card',c::text,true);end $$;
set local role authenticated;
do $$ declare u uuid:=auth.uid();c uuid:=current_setting('test.card')::uuid;k uuid:=gen_random_uuid();v uuid:=gen_random_uuid();begin
 insert into public.custom_categories(user_id,kind,name) values(u,'expense','[TESTE] Viagens');
 insert into public.custom_subcategories(user_id,kind,category,name) values(u,'expense','[TESTE] Viagens','Hospedagem');
 perform public.create_transaction_series_v124(k,'installment',2,10001,'expense','[TESTE] série','[TESTE] Viagens',date '2026-02-05',null,'Hospedagem');
 perform public.create_card_purchase_v124(v,c,date '2026-02-19',2,9001,'[TESTE] cartão','[TESTE] Viagens',date '2026-03-05',5,'Hospedagem');
 if (select count(*) from public.transactions where series_id in(k,v) and subcategory='Hospedagem')<>4 then raise exception 'Missing subcategory';end if;
 begin insert into public.transactions(user_id,kind,description,category,subcategory,amount_cents,occurred_on,status) values(u,'income','[TESTE] errado','[TESTE] Viagens','Hospedagem',100,date '2026-02-05','planned');raise exception 'Expected rejection';exception when sqlstate '22023' then null;end;
 update public.custom_subcategories set archived=true where user_id=u and name='Hospedagem';
 update public.transactions set description='[TESTE] alterado' where series_id=k;
 if (select count(*) from public.transactions where series_id=k and subcategory='Hospedagem')<>2 then raise exception 'Archive changed history';end if;
 perform set_config('request.jwt.claim.sub',gen_random_uuid()::text,true);
 if exists(select 1 from public.custom_categories where name='[TESTE] Viagens') or exists(select 1 from public.custom_subcategories where name='Hospedagem') then raise exception 'Isolation failed';end if;
end $$;
reset role;
rollback;