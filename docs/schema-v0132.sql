-- V0.13.2: minimal private profile, no photo storage or auth permission changes.
create table public.user_profiles(
 user_id uuid primary key references auth.users(id) on delete cascade,
 display_name text not null default '' check(display_name=btrim(display_name) and char_length(display_name)<=80),
 avatar_color text not null default 'blue' check(avatar_color in ('blue','teal','violet','slate','amber','rose'))
);
alter table public.user_profiles enable row level security;
revoke all on public.user_profiles from public,anon,authenticated;
grant select,insert on public.user_profiles to authenticated;
grant update(display_name,avatar_color) on public.user_profiles to authenticated;
create policy profile_owner_read on public.user_profiles for select to authenticated using ((select auth.uid())=user_id);
create policy profile_owner_create on public.user_profiles for insert to authenticated with check ((select auth.uid())=user_id);
create policy profile_owner_update on public.user_profiles for update to authenticated using ((select auth.uid())=user_id) with check ((select auth.uid())=user_id);
create function public.save_profile_v132(p_name text,p_color text) returns jsonb language plpgsql security invoker set search_path='' as $$
declare uid uuid:=auth.uid(); result jsonb;
begin
 if uid is null then raise exception 'Authentication required' using errcode='42501'; end if;
 if p_name is null or char_length(btrim(p_name))>80 or p_color is null or p_color not in ('blue','teal','violet','slate','amber','rose') then raise exception 'Invalid profile' using errcode='22023'; end if;
 insert into public.user_profiles(user_id,display_name,avatar_color) values(uid,btrim(p_name),p_color)
 on conflict(user_id) do update set display_name=excluded.display_name,avatar_color=excluded.avatar_color;
 select jsonb_build_object('display_name',display_name,'avatar_color',avatar_color) into result from public.user_profiles where user_id=uid;
 return result;
end $$;
revoke all on function public.save_profile_v132(text,text) from public,anon,authenticated;
grant execute on function public.save_profile_v132(text,text) to authenticated;
