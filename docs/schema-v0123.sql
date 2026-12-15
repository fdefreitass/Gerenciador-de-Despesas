-- Automatic cycle purchases, opt-in for new entries only. Closing day starts the next cycle.
alter table public.transactions add column purchase_on date;
create table public.card_purchase_requests(
 id uuid primary key,user_id uuid not null references auth.users(id) on delete cascade,
 payload jsonb not null,first_due date not null
);
alter table public.card_purchase_requests enable row level security;
revoke all on public.card_purchase_requests from public,anon,authenticated;
grant select,insert on public.card_purchase_requests to authenticated;
create policy purchase_read on public.card_purchase_requests for select to authenticated using ((select auth.uid())=user_id);
create policy purchase_insert on public.card_purchase_requests for insert to authenticated with check ((select auth.uid())=user_id);
create function public.card_calendar_day(m date,d integer) returns date language sql immutable strict security invoker set search_path='' as $$
 select date_trunc('month',m)::date+least(d,extract(day from (date_trunc('month',m)+interval '1 month - 1 day'))::int)-1
$$;
create function public.card_first_due(p date,c integer,d integer) returns date language plpgsql immutable strict security invoker set search_path='' as $$
declare m date:=date_trunc('month',p)::date;
begin
 if c not between 1 and 31 or d not between 1 and 31 then raise exception 'Invalid days'; end if;
 if p>=public.card_calendar_day(m,c) then m:=(m+interval '1 month')::date; end if;
 if d<=c or public.card_calendar_day(m,d)<=public.card_calendar_day(m,c) then m:=(m+interval '1 month')::date; end if;
 return public.card_calendar_day(m,d);
end $$;
create function public.create_card_purchase_v123(p_id uuid,p_card uuid,p_purchase date,p_count integer,p_total bigint,p_description text,p_category text,p_first date,p_day integer) returns date language plpgsql security invoker set search_path='' as $$
declare uid uuid:=auth.uid(); card public.payment_sources%rowtype; old public.card_purchase_requests%rowtype; first_due date; n integer; args jsonb;
begin
 if uid is null then raise exception 'Authentication required' using errcode='42501'; end if;
 if p_id is null or p_card is null or p_purchase is null or p_purchase not between date '1900-01-01' and date '2100-12-31' or p_count is null or p_count not between 1 and 60 or p_total is null or p_total not between p_count and 99999999999 or p_description is null or char_length(btrim(p_description)) not between 1 and 120 or p_category is null or char_length(btrim(p_category)) not between 1 and 60 or p_first is null or p_day is null then raise exception 'Invalid purchase' using errcode='22023'; end if;
 args:=jsonb_build_array(p_card,p_purchase,p_count,p_total,btrim(p_description),btrim(p_category),p_first,p_day);
 select * into old from public.card_purchase_requests where id=p_id and user_id=uid;
 if found then if old.payload<>args then raise exception 'Request already used'; end if; return old.first_due; end if;
 select * into card from public.payment_sources where user_id=uid and id=p_card and kind='credit_card' and not archived for share;
 if not found or card.closing_day is null or card.due_day is null then raise exception 'Configure card first'; end if;
 first_due:=public.card_first_due(p_purchase,card.closing_day,card.due_day);
 if first_due<>p_first or card.due_day<>p_day then raise exception 'Cycle changed; refresh'; end if;
 if public.card_calendar_day((first_due+make_interval(months=>p_count-1))::date,p_day)>date '2100-12-31' then raise exception 'Date outside range'; end if;
 insert into public.card_purchase_requests(id,user_id,payload,first_due) values(p_id,uid,args,first_due) on conflict(id) do nothing;
 get diagnostics n=row_count;
 if n=0 then select * into old from public.card_purchase_requests where id=p_id and user_id=uid; if not found or old.payload<>args then raise exception 'Request already used'; end if; return old.first_due; end if;
 if p_count>1 then insert into public.transaction_series(id,user_id,mode,entry_count,amount_cents,first_date) values(p_id,uid,'installment',p_count,p_total,first_due); end if;
 insert into public.transactions(user_id,kind,description,category,amount_cents,occurred_on,payment_source_id,status,series_id,series_index,series_count,series_mode,purchase_on)
 select uid,'expense',btrim(p_description),btrim(p_category),p_total/p_count+case when i<=p_total%p_count then 1 else 0 end,public.card_calendar_day((first_due+make_interval(months=>i-1))::date,p_day),p_card,'planned',case when p_count>1 then p_id end,case when p_count>1 then i end,case when p_count>1 then p_count end,case when p_count>1 then 'installment' end,p_purchase from generate_series(1,p_count) i;
 return first_due;
end $$;
revoke all on function public.card_calendar_day(date,integer),public.card_first_due(date,integer,integer),public.create_card_purchase_v123(uuid,uuid,date,integer,bigint,text,text,date,integer) from public,anon,authenticated;
grant execute on function public.card_calendar_day(date,integer),public.card_first_due(date,integer,integer),public.create_card_purchase_v123(uuid,uuid,date,integer,bigint,text,text,date,integer) to authenticated;
