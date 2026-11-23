-- Motor de trámites: definición configurable de flujos y expedientes.

create table tipo_tramite (
    id                       uuid primary key,
    codigo                   varchar(60)  not null,
    version                  int          not null,
    nombre                   varchar(150) not null,
    sigla                    varchar(6)   not null,
    descripcion              varchar(1000),
    activo                   boolean      not null default true,
    unidad_inicial_id        uuid references unidad_organica (id),
    permite_inicio_ciudadano boolean      not null default false,
    creado_en                timestamptz  not null,
    unique (codigo, version)
);
-- Solo una versión activa por código.
create unique index ux_tipo_tramite_activo on tipo_tramite (codigo) where activo;

create table estado (
    id                   uuid primary key,
    tipo_tramite_id      uuid         not null references tipo_tramite (id),
    codigo               varchar(40)  not null,
    nombre               varchar(100) not null,
    es_inicial           boolean      not null default false,
    es_final             boolean      not null default false,
    publico              boolean      not null default true,
    atiende_solicitante  boolean      not null default false,
    orden                int          not null default 0,
    plazo_cantidad       int,
    plazo_unidad         varchar(12) check (plazo_unidad in ('HABILES', 'CALENDARIO', 'HORAS')),
    plazo_alerta_previa  int,
    unique (tipo_tramite_id, codigo)
);

create table hito (
    id              uuid primary key,
    tipo_tramite_id uuid         not null references tipo_tramite (id),
    codigo          varchar(20)  not null,
    nombre          varchar(100) not null,
    unique (tipo_tramite_id, codigo)
);

create table transicion (
    id                          uuid primary key,
    tipo_tramite_id             uuid         not null references tipo_tramite (id),
    origen_id                   uuid         not null references estado (id),
    destino_id                  uuid         not null references estado (id),
    codigo_accion               varchar(40)  not null,
    nombre                      varchar(100) not null,
    permiso_requerido           varchar(60)  not null references permiso (codigo),
    solo_solicitante            boolean      not null default false,
    requiere_checklist_completo boolean      not null default false,
    requiere_comentario         boolean      not null default false,
    emite_cargo                 boolean      not null default false,
    hito_id                     uuid references hito (id),
    orden                       int          not null default 0,
    unique (origen_id, codigo_accion)
);

create table requisito_documental (
    id                    uuid primary key,
    tipo_tramite_id       uuid         not null references tipo_tramite (id),
    codigo                varchar(40)  not null,
    nombre                varchar(200) not null,
    descripcion           varchar(1000),
    obligatorio           boolean      not null default true,
    condicion             jsonb,
    orden                 int          not null default 0,
    servicio_verificacion varchar(40),
    unique (tipo_tramite_id, codigo)
);

create sequence seq_expediente;
create sequence seq_cargo;

create table expediente (
    id                    uuid primary key,
    codigo                varchar(30)  not null unique,
    tipo_tramite_id       uuid         not null references tipo_tramite (id),
    estado_id             uuid         not null references estado (id),
    asunto                varchar(300) not null,
    solicitante_id        uuid         not null references usuario (id),
    unidad_actual_id      uuid references unidad_organica (id),
    responsable_actual_id uuid references usuario (id),
    atributos             jsonb        not null default '{}'::jsonb,
    abierto_en            timestamptz  not null,
    ingreso_estado_en     timestamptz  not null,
    vence_en              timestamptz,
    cerrado_en            timestamptz,
    version               bigint       not null default 0
);
create index ix_expediente_solicitante on expediente (solicitante_id);
create index ix_expediente_bandeja on expediente (unidad_actual_id, responsable_actual_id) where cerrado_en is null;
create index ix_expediente_vence on expediente (vence_en) where cerrado_en is null;

create table movimiento (
    id                           uuid primary key,
    expediente_id                uuid        not null references expediente (id),
    codigo_accion                varchar(40) not null,
    estado_origen                varchar(40),
    estado_destino               varchar(40) not null,
    hito                         varchar(20),
    actor_id                     uuid references usuario (id),
    ocurrido_en                  timestamptz not null,
    comentario                   varchar(2000),
    segundos_en_estado_anterior  bigint      not null default 0
);
create index ix_movimiento_expediente on movimiento (expediente_id, ocurrido_en);
create index ix_movimiento_hito on movimiento (hito) where hito is not null;

create table derivacion (
    id            uuid primary key,
    expediente_id uuid          not null references expediente (id),
    de_unidad_id  uuid references unidad_organica (id),
    a_unidad_id   uuid          not null references unidad_organica (id),
    de_usuario_id uuid          not null references usuario (id),
    a_usuario_id  uuid references usuario (id),
    motivo        varchar(1000) not null,
    derivado_en   timestamptz   not null,
    recibido_en   timestamptz,
    recibido_por  uuid references usuario (id)
);
create index ix_derivacion_expediente on derivacion (expediente_id);
-- A lo sumo una derivación pendiente de recepción por expediente.
create unique index ux_derivacion_pendiente on derivacion (expediente_id) where recibido_en is null;
