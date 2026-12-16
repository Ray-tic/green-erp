create table purchase_emission (
    id bigserial primary key,
    reception_id bigint not null unique,
    purchase_order_id bigint not null,
    event_id uuid not null unique,
    product_reference varchar(50) not null,
    supplier_name varchar(150) not null,
    quantity numeric(14, 3) not null check (quantity > 0),
    unit varchar(20) not null,
    co2e_per_unit_kg numeric(14, 4) check (co2e_per_unit_kg >= 0),
    data_quality varchar(10) check (data_quality in ('DECLARED', 'ESTIMATED', 'VERIFIED')),
    origin_country varchar(80),
    transport_mode varchar(10),
    result_kg_co2e numeric(14, 3),
    status varchar(25) not null check (status in ('CALCULATED', 'NO_ENVIRONMENTAL_DATA')),
    estimate boolean,
    method varchar(60) not null,
    source varchar(255) not null,
    received_on date not null,
    created_at timestamptz not null,
    constraint ck_purchase_emission_status check ((status = 'CALCULATED') = (result_kg_co2e is not null))
);

create index idx_purchase_emission_received_on on purchase_emission (received_on);
