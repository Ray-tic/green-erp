alter table purchase_order
    add column co2e_per_unit_kg numeric(14, 4) check (co2e_per_unit_kg >= 0),
    add column data_quality varchar(10) check (data_quality in ('DECLARED', 'ESTIMATED', 'VERIFIED')),
    add column origin_country varchar(80),
    add column transport_mode varchar(10) check (transport_mode in ('ROAD', 'SEA', 'AIR', 'RAIL'));

update purchase_order o
set co2e_per_unit_kg = offer.co2e_per_unit_kg,
    data_quality = offer.data_quality,
    origin_country = offer.origin_country,
    transport_mode = offer.transport_mode
from supplier_offer offer
where offer.id = o.offer_id;

alter table purchase_order
    alter column origin_country set not null,
    alter column transport_mode set not null,
    add constraint ck_order_environmental_data check ((co2e_per_unit_kg is null) = (data_quality is null));
