create sequence invoice_number_seq start with 1 increment by 1;

create table invoice (
    id bigserial primary key,
    number varchar(30) not null unique,
    order_id bigint not null references customer_order (id),
    customer_id bigint not null references customer (id),
    customer_name varchar(150) not null,
    status varchar(15) not null check (status in ('ISSUED', 'PAID', 'CANCELLED')),
    currency varchar(3) not null,
    total_amount numeric(14, 2) not null check (total_amount >= 0),
    issued_on date not null,
    due_on date not null,
    paid_at timestamptz,
    cancelled_at timestamptz,
    created_by varchar(100) not null,
    created_at timestamptz not null,
    updated_at timestamptz not null,
    check (due_on >= issued_on)
);

create unique index uq_invoice_active_order on invoice (order_id) where status <> 'CANCELLED';
create index idx_invoice_status_due on invoice (status, due_on);
create index idx_invoice_issued_on on invoice (issued_on);
create index idx_invoice_customer on invoice (customer_id);

create table invoice_line (
    id bigserial primary key,
    invoice_id bigint not null references invoice (id) on delete cascade,
    product_reference varchar(50) not null,
    product_name varchar(150) not null,
    unit varchar(20) not null,
    quantity numeric(14, 3) not null check (quantity > 0),
    unit_price numeric(14, 2) not null check (unit_price >= 0),
    line_total numeric(14, 2) not null check (line_total >= 0)
);

create index idx_invoice_line_invoice on invoice_line (invoice_id);
