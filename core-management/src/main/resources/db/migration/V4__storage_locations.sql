create table storage_location (
    id bigserial primary key,
    warehouse_id bigint not null references warehouse (id),
    code varchar(30) not null,
    name varchar(100) not null,
    description varchar(255),
    active boolean not null default true,
    created_at timestamptz not null,
    updated_at timestamptz not null,
    constraint uq_storage_location_code unique (warehouse_id, code)
);

create table location_stock (
    id bigserial primary key,
    product_id bigint not null references product (id),
    location_id bigint not null references storage_location (id),
    quantity numeric(14, 3) not null check (quantity >= 0),
    updated_at timestamptz not null,
    constraint uq_location_stock unique (product_id, location_id)
);

create index idx_location_stock_location on location_stock (location_id);

create table location_movement (
    id bigserial primary key,
    product_id bigint not null references product (id),
    location_id bigint not null references storage_location (id),
    kind varchar(12) not null check (kind in ('ENTRY', 'EXIT', 'MOVE_IN', 'MOVE_OUT')),
    quantity numeric(14, 3) not null check (quantity > 0),
    balance_after numeric(14, 3) not null check (balance_after >= 0),
    stock_movement_id bigint references stock_movement (id),
    reason varchar(255),
    performed_by varchar(100) not null,
    created_at timestamptz not null
);

create index idx_location_movement_product on location_movement (product_id, created_at desc);
create index idx_location_movement_location on location_movement (location_id, created_at desc);
