create table product (
    id varchar(36) not null primary key,
    sku varchar(64) not null unique,
    name varchar(200) not null,
    price_cents bigint not null,
    quantity integer not null,
    updated_at bigint not null
);

create table import_job (
    id varchar(36) not null primary key,
    file_name varchar(255) not null,
    format varchar(10),
    status varchar(30) not null,
    total_rows integer not null,
    imported_rows integer not null,
    failed_rows integer not null,
    message varchar(500),
    created_at bigint not null,
    finished_at bigint not null
);

create index import_job_created_at on import_job (created_at);

create table import_row_error (
    id varchar(36) not null primary key,
    job_id varchar(36) not null references import_job (id),
    row_num integer not null,
    field varchar(20) not null,
    message varchar(500) not null
);

create index import_row_error_job on import_row_error (job_id, row_num);
