create table stock_receipt (
    id uuid primary key,
    client_id varchar(64) not null,
    request_key varchar(100) not null,
    sku varchar(64) not null,
    location varchar(32) not null,
    lot_code varchar(64) not null,
    expires_on date not null,
    quantity int not null check (quantity > 0),
    unique (client_id, request_key)
);

create table inventory_order (
    id uuid primary key references reservation (id),
    destination varchar(64) not null,
    inventory_status varchar(32) not null check (inventory_status = 'STOCK_RESERVED')
);

insert into inventory_order (id, destination, inventory_status)
select id, destination, 'STOCK_RESERVED' from reservation where status = 'CONFIRMED';

create table dashboard_receipt (
    receipt_id uuid primary key references stock_receipt (id),
    updated_at timestamptz not null default now()
);
