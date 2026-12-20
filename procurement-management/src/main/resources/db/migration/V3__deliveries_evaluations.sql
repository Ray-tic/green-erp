alter table purchase_order
    add column lead_time_days integer,
    add column sent_at timestamptz,
    add column expected_delivery_on date;

update purchase_order o
set lead_time_days = offer.lead_time_days
from supplier_offer offer
where offer.id = o.offer_id;

alter table purchase_order
    alter column lead_time_days set not null,
    add constraint ck_order_lead_time check (lead_time_days >= 0);

create table delivery (
    id bigserial primary key,
    purchase_order_id bigint not null references purchase_order (id),
    quantity numeric(14, 3) not null check (quantity > 0),
    carrier varchar(100),
    tracking_reference varchar(100),
    status varchar(12) not null check (status in ('PLANNED', 'IN_TRANSIT', 'DELIVERED', 'CANCELLED')),
    expected_on date not null,
    shipped_at timestamptz,
    delivered_at timestamptz,
    created_by varchar(100) not null,
    created_at timestamptz not null,
    updated_at timestamptz not null
);

create index idx_delivery_order on delivery (purchase_order_id);
create index idx_delivery_status_expected on delivery (status, expected_on);

alter table reception
    add column delivery_id bigint references delivery (id),
    add column lot_reference varchar(100);

create table supplier_rating (
    id bigserial primary key,
    supplier_id bigint not null references supplier (id),
    purchase_order_id bigint references purchase_order (id),
    rating smallint not null check (rating between 1 and 5),
    comment varchar(255),
    rated_by varchar(100) not null,
    rated_at timestamptz not null
);

create unique index uq_supplier_rating_order on supplier_rating (purchase_order_id) where purchase_order_id is not null;
create index idx_supplier_rating_supplier on supplier_rating (supplier_id);
