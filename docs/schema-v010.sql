create function public.keep_account_opening_date() returns trigger language plpgsql security invoker set search_path='' as $$
begin
 if new.opening_date is distinct from old.opening_date or new.source_id is distinct from old.source_id or new.user_id is distinct from old.user_id then raise exception 'Opening date and account are fixed; correct the opening amount only' using errcode='22023'; end if;
 return new;
end $$;
revoke all on function public.keep_account_opening_date() from public,anon,authenticated;
create trigger account_opening_identity_fixed before update on public.account_openings for each row execute function public.keep_account_opening_date();
