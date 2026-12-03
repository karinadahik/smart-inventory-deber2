-- Opt-in fixture. Reject databases where the original demo stock has been used.
do $$
begin
    if exists (select 1 from reservation)
       or (select count(*) from batch) <> 5
       or exists (
           select 1 from batch
           where location <> 'BOD-UIO'
              or (sku, lot_code, physical, reserved) not in (
                  ('SKU-1001', 'L-OLD', 20, 0),
                  ('SKU-1001', 'L-B', 30, 0),
                  ('SKU-1001', 'L-A', 40, 5),
                  ('SKU-1001', 'L-C', 100, 0),
                  ('SKU-2002', 'M-1', 25, 0)
              )
       ) then
        raise exception 'Relative demo fixtures require a fresh, disposable database';
    end if;
end $$;

update batch
set expires_on = (current_timestamp at time zone 'UTC')::date + case lot_code
    when 'L-OLD' then -30
    when 'L-B' then 30
    when 'L-A' then 60
    when 'L-C' then 120
    when 'M-1' then 90
end;
