-- V0.12.4: user-owned category catalog. Stable text keys preserve existing reports.
create table public.custom_categories(
 user_id uuid not null references auth.users(id) on delete cascade,
 kind text not null check(kind in ('income','expense')),
 name text not null check(name=btrim(name) and char_length(name) between 1 and 60),
 archived boolean not null default false,
 primary key(user_id,kind,name)
);
create table public.custom_subcategories(
 user_id uuid not null references auth.users(id) on delete cascade,
 kind text not null check(kind in ('income','expense')),
 category text not null check(category=btrim(category) and char_length(category) between 1 and 60),
 name text not null check(name=btrim(name) and char_length(name) between 1 and 60),
 archived boolean not null default false,
 primary key(user_id,kind,category,name)
);
alter table public.custom_categories enable row level security;
alter table public.custom_subcategories enable row level security;
revoke all on public.custom_categories,public.custom_subcategories from public,anon,authenticated;
grant select,insert on public.custom_categories,public.custom_subcategories to authenticated;
grant update(archived) on public.custom_categories,public.custom_subcategories to authenticated;
create policy category_owner_read on public.custom_categories for select to authenticated using ((select auth.uid())=user_id);
create policy category_owner_insert on public.custom_categories for insert to authenticated with check ((select auth.uid())=user_id);
create policy category_owner_update on public.custom_categories for update to authenticated using ((select auth.uid())=user_id) with check ((select auth.uid())=user_id);
create policy subcategory_owner_read on public.custom_subcategories for select to authenticated using ((select auth.uid())=user_id);
create policy subcategory_owner_insert on public.custom_subcategories for insert to authenticated with check ((select auth.uid())=user_id);
create policy subcategory_owner_update on public.custom_subcategories for update to authenticated using ((select auth.uid())=user_id) with check ((select auth.uid())=user_id);
alter table public.transactions add column subcategory text check(subcategory is null or (subcategory=btrim(subcategory) and char_length(subcategory) between 1 and 60));
create function public.validate_subcategory_v124() returns trigger language plpgsql security invoker set search_path='' as $$
begin
 if new.subcategory is null then return new; end if;
 if tg_op='UPDATE' then
  if (new.user_id,new.kind,new.category,new.subcategory) is not distinct from (old.user_id,old.kind,old.category,old.subcategory) then return new; end if;
 end if;
 if not exists(select 1 from public.custom_subcategories s where s.user_id=new.user_id and s.kind=new.kind and s.category=new.category and s.name=new.subcategory and not s.archived) then raise exception 'Invalid or archived subcategory' using errcode='22023'; end if;
 return new;
end $$;
revoke all on function public.validate_subcategory_v124() from public,anon,authenticated;
create trigger validate_subcategory_v124 before insert or update on public.transactions for each row execute function public.validate_subcategory_v124();
CREATE OR REPLACE FUNCTION public.create_transaction_series_v124(p_id uuid, p_mode text, p_count integer, p_amount_cents bigint, p_kind text, p_description text, p_category text, p_first_date date, p_source_id uuid, p_subcategory text)
 RETURNS integer
 LANGUAGE plpgsql
 SET search_path TO ''
AS $function$
declare uid uuid:=auth.uid(); inserted integer; existing public.transaction_series%rowtype;
begin
 if uid is null then raise exception 'Authentication required' using errcode='42501'; end if;
 if p_id is null or p_mode is null or p_mode not in ('installment','recurring') or p_count is null or p_count not between 2 and 60
 or p_amount_cents is null or p_amount_cents not between 1 and 99999999999 or (p_mode='installment' and p_amount_cents<p_count)
 or p_kind is null or p_kind not in ('income','expense') or (p_mode='installment' and p_kind<>'expense')
 or p_description is null or char_length(btrim(p_description)) not between 1 and 120 or p_category is null or char_length(btrim(p_category)) not between 1 and 60
 or p_first_date is null or p_first_date not between date '1900-01-01' and date '2100-12-31' then raise exception 'Invalid series parameters' using errcode='22023'; end if;
 if p_source_id is not null and not exists(select 1 from public.payment_sources where user_id=uid and id=p_source_id and not archived) then raise exception 'Invalid payment source' using errcode='22023'; end if;
 insert into public.transaction_series(id,user_id,mode,entry_count,amount_cents,first_date) values(p_id,uid,p_mode,p_count,p_amount_cents,p_first_date) on conflict(user_id,id) do nothing;
 get diagnostics inserted=row_count;
 if inserted=0 then
  select * into existing from public.transaction_series where user_id=uid and id=p_id;
  if existing.mode<>p_mode or existing.entry_count<>p_count or existing.amount_cents<>p_amount_cents or existing.first_date<>p_first_date then raise exception 'Request identifier already used' using errcode='22023'; end if;
  return 0;
 end if;
 insert into public.transactions(user_id,kind,description,category,amount_cents,occurred_on,payment_source_id,status,series_id,series_index,series_count,series_mode,subcategory)
 select uid,p_kind,btrim(p_description),btrim(p_category),
 case when p_mode='installment' then p_amount_cents/p_count + case when i<=p_amount_cents%p_count then 1 else 0 end else p_amount_cents end,
 (p_first_date+make_interval(months=>i-1))::date,p_source_id,'planned',p_id,i,p_count,p_mode,p_subcategory from generate_series(1,p_count) as i;
 return p_count;
end $function$
;
CREATE OR REPLACE FUNCTION public.create_card_purchase_v124(p_id uuid, p_card uuid, p_purchase date, p_count integer, p_total bigint, p_description text, p_category text, p_first date, p_day integer,p_subcategory text)
 RETURNS date
 LANGUAGE plpgsql
 SET search_path TO ''
AS $function$
declare uid uuid:=auth.uid(); card public.payment_sources%rowtype; old public.card_purchase_requests%rowtype; first_due date; n integer; args jsonb;
begin
 if uid is null then raise exception 'Authentication required' using errcode='42501'; end if;
 if p_id is null or p_card is null or p_purchase is null or p_purchase not between date '1900-01-01' and date '2100-12-31' or p_count is null or p_count not between 1 and 60 or p_total is null or p_total not between p_count and 99999999999 or p_description is null or char_length(btrim(p_description)) not between 1 and 120 or p_category is null or char_length(btrim(p_category)) not between 1 and 60 or p_first is null or p_day is null then raise exception 'Invalid purchase' using errcode='22023'; end if;
 args:=jsonb_build_array(p_card,p_purchase,p_count,p_total,btrim(p_description),btrim(p_category),p_first,p_day,p_subcategory);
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
 insert into public.transactions(user_id,kind,description,category,amount_cents,occurred_on,payment_source_id,status,series_id,series_index,series_count,series_mode,purchase_on,subcategory)
 select uid,'expense',btrim(p_description),btrim(p_category),p_total/p_count+case when i<=p_total%p_count then 1 else 0 end,public.card_calendar_day((first_due+make_interval(months=>i-1))::date,p_day),p_card,'planned',case when p_count>1 then p_id end,case when p_count>1 then i end,case when p_count>1 then p_count end,case when p_count>1 then 'installment' end,p_purchase,p_subcategory from generate_series(1,p_count) i;
 return first_due;
end $function$
;
revoke all on function public.create_transaction_series_v124(uuid,text,integer,bigint,text,text,text,date,uuid,text),public.create_card_purchase_v124(uuid,uuid,date,integer,bigint,text,text,date,integer,text) from public,anon,authenticated;
grant execute on function public.create_transaction_series_v124(uuid,text,integer,bigint,text,text,text,date,uuid,text),public.create_card_purchase_v124(uuid,uuid,date,integer,bigint,text,text,date,integer,text) to authenticated;
