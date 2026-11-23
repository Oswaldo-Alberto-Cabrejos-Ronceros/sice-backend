-- Notificaciones: casilla electrónica, correo y SMS, con plantillas configurables y control de recordatorios.

create table plantilla_notificacion (
    id           uuid primary key,
    tipo_tramite varchar(60),
    evento       varchar(60)   not null,
    asunto       varchar(200)  not null,
    cuerpo       varchar(2000) not null,
    canales      varchar(40)   not null default '',
    activa       boolean       not null default true,
    silenciada   boolean       not null default false
);
create unique index ux_plantilla_evento on plantilla_notificacion (coalesce(tipo_tramite, '*'), evento) where activa;

create table notificacion (
    id              uuid primary key,
    destinatario_id uuid          not null references usuario (id),
    canal           varchar(10)   not null,
    direccion       varchar(160),
    tipo            varchar(60)   not null,
    asunto          varchar(200)  not null,
    cuerpo          varchar(4000) not null,
    expediente_id   uuid references expediente (id),
    creada_en       timestamptz   not null,
    estado          varchar(10)   not null,
    enviada_en      timestamptz,
    intentos        int           not null default 0,
    error           varchar(500),
    leida_en        timestamptz
);
create index ix_notificacion_casilla on notificacion (destinatario_id, canal, creada_en desc);
create index ix_notificacion_fallidas on notificacion (estado) where estado = 'FALLIDA';

create table recordatorio_enviado (
    id            uuid primary key,
    expediente_id uuid        not null references expediente (id),
    estado        varchar(40) not null,
    vence_en      timestamptz not null,
    tipo          varchar(20) not null,
    enviado_en    timestamptz not null,
    unique (expediente_id, estado, vence_en, tipo)
);

-- Plantillas generales (cualquier trámite). Variables: {codigo} {tramite} {estado} {comentario} {venceEn} {nombre} {enlace} {cargo}
insert into plantilla_notificacion (id, tipo_tramite, evento, asunto, cuerpo, canales) values
    (gen_random_uuid(), null, 'TRANSICION', 'Su expediente {codigo} está: {estado}',
     'Estimado(a) {nombre}: su expediente {codigo} ({tramite}) cambió de estado a «{estado}». {comentario}' || chr(10) || 'Revíselo en {enlace}', 'CORREO'),
    (gen_random_uuid(), null, 'TRANSICION:OBSERVAR', 'Observación en su expediente {codigo}',
     'Estimado(a) {nombre}: su expediente {codigo} fue observado: {comentario}. Tiene plazo hasta el {venceEn} para subsanar.' || chr(10) || 'Ingrese a {enlace}', 'CORREO,SMS'),
    (gen_random_uuid(), null, 'CARGO_EMITIDO', 'Cargo electrónico {cargo}',
     'Se registró la recepción de su expediente {codigo} con el cargo {cargo}. Puede descargarlo en {enlace}', 'CORREO'),
    (gen_random_uuid(), null, 'DERIVACION', 'Expediente {codigo} derivado a usted',
     'Se le derivó el expediente {codigo} ({tramite}). Motivo: {comentario}.' || chr(10) || '{enlace}', ''),
    (gen_random_uuid(), null, 'RECORDATORIO', 'Recordatorio: plazo de {codigo} vence el {venceEn}',
     'Estimado(a) {nombre}: el plazo de la etapa «{estado}» del expediente {codigo} vence el {venceEn}.' || chr(10) || '{enlace}', 'CORREO,SMS'),
    (gen_random_uuid(), null, 'VENCIDO', 'Plazo vencido en el expediente {codigo}',
     'El plazo de la etapa «{estado}» del expediente {codigo} venció el {venceEn}.' || chr(10) || '{enlace}', 'CORREO');
