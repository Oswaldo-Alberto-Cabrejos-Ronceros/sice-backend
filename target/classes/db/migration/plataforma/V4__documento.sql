-- Documentos y versiones con hash SHA-256. Las versiones son inmutables.

create table documento (
    id               uuid primary key,
    expediente_id    uuid        not null references expediente (id),
    requisito_codigo varchar(40) not null,
    generado         boolean     not null default false,
    version_vigente  int         not null default 0,
    creado_en        timestamptz not null,
    version          bigint      not null default 0
);
create index ix_documento_expediente on documento (expediente_id);
create unique index ux_documento_requisito on documento (expediente_id, requisito_codigo) where not generado;

create table version_documento (
    id             uuid primary key,
    documento_id   uuid         not null references documento (id),
    numero         int          not null,
    nombre_archivo varchar(120) not null,
    tamano         bigint       not null,
    sha256         varchar(64)  not null,
    ruta           varchar(200) not null,
    cargado_por    uuid references usuario (id),
    cargado_en     timestamptz  not null,
    unique (documento_id, numero)
);
create index ix_version_sha256 on version_documento (sha256);

create table cargo_electronico (
    id                   uuid primary key,
    expediente_id        uuid         not null references expediente (id),
    numero_registro      varchar(30)  not null unique,
    motivo               varchar(300) not null,
    emitido_en           timestamptz  not null,
    emitido_por          uuid references usuario (id),
    version_documento_id uuid         not null references version_documento (id),
    sha256               varchar(64)  not null
);
create index ix_cargo_expediente on cargo_electronico (expediente_id);
