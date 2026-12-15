begin;
do $$ declare u uuid;begin select id into u from auth.users limit 1;if u is null then raise exception 'Test user required';end if;perform set_config('request.jwt.claim.sub',u::text,true);end $$;
set local role authenticated;
do $$ declare uid uuid:=auth.uid();v jsonb;begin
 v:=public.save_profile_v132('  Teste Perfil  ','teal');
 if v->>'display_name'<>'Teste Perfil' or v->>'avatar_color'<>'teal' then raise exception 'Profile mismatch';end if;
 v:=public.save_profile_v132('Outro nome','rose');
 if (select count(*) from public.user_profiles where user_id=uid)<>1 or v->>'avatar_color'<>'rose' then raise exception 'Upsert failed';end if;
 begin perform public.save_profile_v132('Teste','invalid');raise exception 'Expected rejection';exception when sqlstate '22023' then null;end;
 perform set_config('request.jwt.claim.sub',gen_random_uuid()::text,true);
 if exists(select 1 from public.user_profiles where user_id=uid) then raise exception 'Owner leak';end if;
 update public.user_profiles set display_name='Forbidden' where user_id=uid;
 if found then raise exception 'Cross owner update';end if;
end $$;
reset role;
rollback;