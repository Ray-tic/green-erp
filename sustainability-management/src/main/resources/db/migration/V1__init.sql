create table resource_type (
    id bigserial primary key,
    code varchar(30) not null unique,
    name varchar(100) not null,
    unit varchar(20) not null,
    active boolean not null default true
);

insert into resource_type (code, name, unit) values
    ('ELECTRICITY', 'Électricité', 'kWh'),
    ('WATER', 'Eau', 'm3');

create table emission_factor (
    id bigserial primary key,
    activity_type varchar(10) not null check (activity_type in ('RESOURCE', 'WASTE')),
    subject_code varchar(60) not null,
    value_kg_co2e_per_unit numeric(14, 6) not null check (value_kg_co2e_per_unit >= 0),
    unit varchar(20) not null,
    source varchar(255) not null,
    valid_from date not null,
    valid_to date,
    notes varchar(500),
    demo_data boolean not null default false,
    created_at timestamptz not null,
    updated_at timestamptz not null,
    constraint uq_emission_factor unique (activity_type, subject_code, valid_from),
    constraint ck_emission_factor_validity check (valid_to is null or valid_to >= valid_from)
);

insert into emission_factor
    (activity_type, subject_code, value_kg_co2e_per_unit, unit, source, valid_from, notes, demo_data, created_at, updated_at)
values
    ('RESOURCE', 'ELECTRICITY', 0.450000, 'kWh',
     'DONNÉE FICTIVE de démonstration : à remplacer par un facteur documenté', date '2026-01-01',
     'Valeur arbitraire pour la démonstration, sans valeur scientifique', true, now(), now()),
    ('RESOURCE', 'WATER', 0.300000, 'm3',
     'DONNÉE FICTIVE de démonstration : à remplacer par un facteur documenté', date '2026-01-01',
     'Valeur arbitraire pour la démonstration, sans valeur scientifique', true, now(), now()),
    ('WASTE', 'CARDBOARD', 0.100000, 'kg',
     'DONNÉE FICTIVE de démonstration : à remplacer par un facteur documenté', date '2026-01-01',
     'Valeur arbitraire pour la démonstration, sans valeur scientifique', true, now(), now()),
    ('WASTE', 'PLASTIC', 0.500000, 'kg',
     'DONNÉE FICTIVE de démonstration : à remplacer par un facteur documenté', date '2026-01-01',
     'Valeur arbitraire pour la démonstration, sans valeur scientifique', true, now(), now());

create table consumption (
    id bigserial primary key,
    resource_type_id bigint not null references resource_type (id),
    quantity numeric(14, 3) not null check (quantity > 0),
    unit varchar(20) not null,
    period_start date not null,
    period_end date not null,
    site varchar(100),
    activity varchar(100),
    data_quality varchar(10) not null check (data_quality in ('DECLARED', 'ESTIMATED', 'VERIFIED')),
    source varchar(255),
    recorded_by varchar(100) not null,
    created_at timestamptz not null,
    constraint ck_consumption_period check (period_end >= period_start)
);

create index idx_consumption_period on consumption (period_start);

create table waste_record (
    id bigserial primary key,
    waste_type varchar(60) not null,
    quantity_kg numeric(14, 3) not null check (quantity_kg > 0),
    period_start date not null,
    period_end date not null,
    site varchar(100),
    activity varchar(100),
    data_quality varchar(10) not null check (data_quality in ('DECLARED', 'ESTIMATED', 'VERIFIED')),
    source varchar(255),
    recorded_by varchar(100) not null,
    created_at timestamptz not null,
    constraint ck_waste_period check (period_end >= period_start)
);

create index idx_waste_period on waste_record (period_start);

create table recycling_record (
    id bigserial primary key,
    waste_type varchar(60) not null,
    quantity_kg numeric(14, 3) not null check (quantity_kg > 0),
    treatment varchar(10) not null check (treatment in ('RECYCLED', 'RECOVERED')),
    period_start date not null,
    period_end date not null,
    site varchar(100),
    activity varchar(100),
    data_quality varchar(10) not null check (data_quality in ('DECLARED', 'ESTIMATED', 'VERIFIED')),
    source varchar(255),
    recorded_by varchar(100) not null,
    created_at timestamptz not null,
    constraint ck_recycling_period check (period_end >= period_start)
);

create index idx_recycling_period on recycling_record (period_start);

create table emission_calculation (
    id bigserial primary key,
    source_type varchar(12) not null check (source_type in ('CONSUMPTION', 'WASTE')),
    source_id bigint not null,
    input_quantity numeric(14, 3) not null,
    input_unit varchar(20) not null,
    input_data_quality varchar(10) not null check (input_data_quality in ('DECLARED', 'ESTIMATED', 'VERIFIED')),
    factor_id bigint not null references emission_factor (id),
    factor_value numeric(14, 6) not null,
    factor_unit varchar(20) not null,
    factor_source varchar(255) not null,
    factor_valid_from date not null,
    result_kg_co2e numeric(14, 3) not null,
    estimate boolean not null,
    method varchar(60) not null,
    calculated_at timestamptz not null,
    superseded_at timestamptz
);

create unique index uq_current_emission_calculation
    on emission_calculation (source_type, source_id)
    where superseded_at is null;

create table threshold (
    id bigserial primary key,
    name varchar(150) not null,
    metric varchar(15) not null check (metric in ('CONSUMPTION', 'WASTE', 'EMISSIONS')),
    subject_code varchar(60),
    site varchar(100),
    limit_value numeric(14, 3) not null check (limit_value > 0),
    unit varchar(20) not null,
    active boolean not null default true,
    created_at timestamptz not null
);

create table alert (
    id bigserial primary key,
    threshold_id bigint not null references threshold (id),
    period_month date not null,
    observed_value numeric(14, 3) not null,
    limit_value numeric(14, 3) not null,
    unit varchar(20) not null,
    status varchar(15) not null check (status in ('OPEN', 'ACKNOWLEDGED')),
    message varchar(255) not null,
    acknowledged_by varchar(100),
    created_at timestamptz not null,
    updated_at timestamptz not null,
    constraint uq_alert_threshold_month unique (threshold_id, period_month)
);
