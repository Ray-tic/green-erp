create table supplier (
    id bigserial primary key,
    name varchar(150) not null unique,
    email varchar(150),
    phone varchar(40),
    country varchar(80) not null,
    address varchar(255),
    active boolean not null default true
);

create table purchase_request (
    id bigserial primary key,
    product_id bigint not null,
    product_reference varchar(50) not null,
    product_name varchar(150) not null,
    unit varchar(20) not null,
    requested_quantity numeric(14, 3) not null check (requested_quantity > 0),
    status varchar(30) not null
        check (status in ('PENDING_VALIDATION', 'VALIDATED', 'ORDERED', 'CANCELLED')),
    source_event_id uuid unique,
    reason varchar(255),
    created_by varchar(100) not null,
    created_at timestamptz not null,
    updated_at timestamptz not null
);

create index idx_purchase_request_product on purchase_request (product_id);

create table supplier_offer (
    id bigserial primary key,
    purchase_request_id bigint not null references purchase_request (id),
    supplier_id bigint not null references supplier (id),
    unit_price numeric(14, 4) not null check (unit_price > 0),
    currency varchar(3) not null,
    lead_time_days integer not null check (lead_time_days >= 0),
    origin_country varchar(80) not null,
    transport_mode varchar(10) not null check (transport_mode in ('ROAD', 'SEA', 'AIR', 'RAIL')),
    co2e_per_unit_kg numeric(14, 4) check (co2e_per_unit_kg >= 0),
    data_quality varchar(10) check (data_quality in ('DECLARED', 'ESTIMATED', 'VERIFIED')),
    valid_until date,
    status varchar(10) not null check (status in ('SUBMITTED', 'SELECTED', 'REJECTED')),
    created_at timestamptz not null,
    constraint uq_offer_request_supplier unique (purchase_request_id, supplier_id),
    constraint ck_offer_environmental_data check ((co2e_per_unit_kg is null) = (data_quality is null))
);

create table purchase_order (
    id bigserial primary key,
    purchase_request_id bigint not null references purchase_request (id),
    offer_id bigint not null unique references supplier_offer (id),
    supplier_id bigint not null references supplier (id),
    product_id bigint not null,
    product_reference varchar(50) not null,
    product_name varchar(150) not null,
    unit varchar(20) not null,
    quantity numeric(14, 3) not null check (quantity > 0),
    received_quantity numeric(14, 3) not null default 0,
    unit_price numeric(14, 4) not null,
    currency varchar(3) not null,
    destination_warehouse_id bigint not null,
    status varchar(20) not null
        check (status in ('CREATED', 'SENT', 'PARTIALLY_RECEIVED', 'RECEIVED', 'CANCELLED')),
    created_by varchar(100) not null,
    created_at timestamptz not null,
    updated_at timestamptz not null,
    constraint ck_order_received_quantity check (received_quantity >= 0 and received_quantity <= quantity)
);

create table reception (
    id bigserial primary key,
    purchase_order_id bigint not null references purchase_order (id),
    quantity numeric(14, 3) not null check (quantity > 0),
    client_reference varchar(100),
    note varchar(255),
    received_by varchar(100) not null,
    received_at timestamptz not null,
    event_id uuid not null unique,
    event_published_at timestamptz
);

create unique index uq_reception_client_reference
    on reception (purchase_order_id, client_reference)
    where client_reference is not null;

create index idx_reception_unpublished on reception (id) where event_published_at is null;
