alter table snapshot_section drop constraint snapshot_section_section_check;

alter table snapshot_section add constraint snapshot_section_section_check
    check (section in ('STOCK', 'PROCUREMENT', 'SUPPLIERS', 'ENVIRONMENT', 'COMMERCIAL'));
