create table public.payment_sources (
 id uuid primary key default gen_random_uuid(),
 user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
 name text not null check (char_length(btrim(name)) between 1 and 60),
 kind text not null check (kind in ('bank','cash','credit_card','other')),
 archived boolean not null default false,
 created_at timestamptz not null default now(),
 unique(user_id,id)
);
create index payment_sources_user_idx on public.payment_sources(user_id,archived);
alter table public.payment_sources enable row level security;
revoke all on public.payment_sources from public, anon, authenticated;
grant select,insert,update on public.payment_sources to authenticated;
create policy payment_sources_select on public.payment_sources for select to authenticated using ((select auth.uid())=user_id);
create policy payment_sources_insert on public.payment_sources for insert to authenticated with check ((select auth.uid())=user_id);
create policy payment_sources_update on public.payment_sources for update to authenticated using ((select auth.uid())=user_id) with check ((select auth.uid())=user_id);
alter table public.transactions add column payment_source_id uuid,
 add column status text not null default 'settled' check (status in ('planned','settled')),
 add constraint transactions_source_owner_fk foreign key (user_id,payment_source_id) references public.payment_sources(user_id,id) on delete no action;
create index transactions_source_idx on public.transactions(user_id,payment_source_id);
