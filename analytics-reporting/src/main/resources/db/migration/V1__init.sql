create table snapshot (
    id bigserial primary key,
    taken_at timestamptz not null,
    trigger_type varchar(10) not null check (trigger_type in ('MANUAL', 'SCHEDULED', 'REPORT')),
    period_from date not null,
    period_to date not null
);

create table snapshot_section (
    id bigserial primary key,
    snapshot_id bigint not null references snapshot (id),
    section varchar(20) not null check (section in ('STOCK', 'PROCUREMENT', 'SUPPLIERS', 'ENVIRONMENT')),
    status varchar(15) not null check (status in ('AVAILABLE', 'UNAVAILABLE')),
    source varchar(60) not null,
    error varchar(255),
    collected_at timestamptz not null,
    period_from date not null,
    period_to date not null,
    constraint uq_snapshot_section unique (snapshot_id, section)
);

create index idx_snapshot_section_status on snapshot_section (section, status, id desc);

create table kpi_value (
    id bigserial primary key,
    snapshot_id bigint not null references snapshot (id),
    section varchar(20) not null,
    metric varchar(80) not null,
    dimension varchar(120),
    numeric_value numeric(18, 3),
    unit varchar(20),
    note varchar(255)
);

create index idx_kpi_value_snapshot on kpi_value (snapshot_id, section);
create index idx_kpi_value_metric on kpi_value (metric, dimension);

create table report (
    id bigserial primary key,
    period_from date not null,
    period_to date not null,
    file_name varchar(200) not null,
    content text not null,
    snapshot_id bigint not null references snapshot (id),
    created_by varchar(100) not null,
    created_at timestamptz not null
);
