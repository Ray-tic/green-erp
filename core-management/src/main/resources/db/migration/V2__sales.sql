create table customer (
    id bigserial primary key,
    code varchar(30) not null unique,
    name varchar(150) not null,
    email varchar(150),
    phone varchar(40),
    address varchar(255),
    active boolean not null default true,
    created_at timestamptz not null,
    updated_at timestamptz not null
);

create sequence customer_order_number_seq start with 1 increment by 1;

create table customer_order (
    id bigserial primary key,
    number varchar(30) not null unique,
    customer_id bigint not null references customer (id),
    warehouse_id bigint not null references warehouse (id),
    status varchar(15) not null check (status in ('DRAFT', 'CONFIRMED', 'DELIVERED', 'CANCELLED')),
    currency varchar(3) not null,
    total_amount numeric(14, 2) not null check (total_amount >= 0),
    notes varchar(500),
    created_by varchar(100) not null,
    created_at timestamptz not null,
    updated_at timestamptz not null,
    confirmed_at timestamptz,
    delivered_at timestamptz,
    cancelled_at timestamptz
);

create index idx_customer_order_customer on customer_order (customer_id);
create index idx_customer_order_status on customer_order (status, id desc);
create index idx_customer_order_delivered_at on customer_order (delivered_at) where status = 'DELIVERED';

create table order_line (
    id bigserial primary key,
    order_id bigint not null references customer_order (id) on delete cascade,
    product_id bigint not null references product (id),
    quantity numeric(14, 3) not null check (quantity > 0),
    unit_price numeric(14, 2) not null check (unit_price >= 0),
    constraint uq_order_line_product unique (order_id, product_id)
);

create index idx_order_line_product on order_line (product_id);
