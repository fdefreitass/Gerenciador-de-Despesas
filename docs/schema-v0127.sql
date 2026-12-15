-- V0.12.7: automatic-cycle purchases can only change payment status through linked invoice payment.
-- Legacy/manual entries remain compatible. Payment/void internal security-definer routines are unaffected.
create function public.guard_card_cycle_v127() returns trigger language plpgsql security invoker set search_path='' as $$
begin
 if current_user not in ('authenticated','anon') then return new; end if;
 if tg_op='UPDATE' then
  if new.purchase_on is distinct from old.purchase_on then raise exception 'Original purchase date is immutable' using errcode='22023'; end if;
  if old.purchase_on is not null and (new.status,new.kind,new.payment_source_id) is distinct from (old.status,old.kind,old.payment_source_id) then raise exception 'Automatic card purchases must be paid through the invoice' using errcode='22023'; end if;
 elsif new.purchase_on is not null and new.status<>'planned' then
  raise exception 'Automatic card purchases must start pending' using errcode='22023';
 end if;
 if new.purchase_on is not null and (new.kind<>'expense' or new.occurred_on<new.purchase_on or not exists(select 1 from public.payment_sources s where s.id=new.payment_source_id and s.user_id=new.user_id and s.kind='credit_card')) then raise exception 'Invalid automatic card purchase' using errcode='22023'; end if;
 return new;
end $$;
revoke all on function public.guard_card_cycle_v127() from public,anon,authenticated;
create trigger guard_card_cycle_v127 before insert or update on public.transactions for each row execute function public.guard_card_cycle_v127();
