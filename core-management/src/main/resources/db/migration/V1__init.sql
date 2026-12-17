create table category (
    id bigserial primary key,
    name varchar(100) not null unique,
    description varchar(500),
    active boolean not null default true
);

create table warehouse (
    id bigserial primary key,
    code varchar(30) not null unique,
    name varchar(100) not null,
    address varchar(255),
    active boolean not null default true
);

create table product (
    id bigserial primary key,
    reference varchar(50) not null unique,
    name varchar(150) not null,
    description varchar(1000),
    category_id bigint not null references category (id),
    unit varchar(20) not null,
    minimum_threshold numeric(14, 3) not null default 0 check (minimum_threshold >= 0),
    active boolean not null default true,
    created_at timestamptz not null,
    updated_at timestamptz not null
);

create index idx_product_category on product (category_id);

create table stock (
    id bigserial primary key,
    product_id bigint not null references product (id),
    warehouse_id bigint not null references warehouse (id),
    quantity numeric(14, 3) not null default 0 check (quantity >= 0),
    version bigint not null default 0,
    constraint uq_stock_product_warehouse unique (product_id, warehouse_id)
);

create table stock_movement (
    id bigserial primary key,
    product_id bigint not null references product (id),
    warehouse_id bigint not null references warehouse (id),
    type varchar(20) not null check (type in ('ENTRY', 'EXIT', 'TRANSFER_IN', 'TRANSFER_OUT')),
    quantity numeric(14, 3) not null check (quantity > 0),
    balance_after numeric(14, 3) not null,
    reason varchar(255),
    external_reference varchar(100),
    transfer_id uuid,
    performed_by varchar(100) not null,
    created_at timestamptz not null
);

create index idx_stock_movement_product on stock_movement (product_id, created_at desc);
create index idx_stock_movement_warehouse on stock_movement (warehouse_id, created_at desc);

create unique index uq_stock_movement_external_reference
    on stock_movement (external_reference, product_id, type)
    where external_reference is not null;
