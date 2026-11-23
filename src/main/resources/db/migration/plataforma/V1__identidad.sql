-- Identidad y acceso: permisos, roles (RBAC extensible), usuarios, sesiones y consentimientos.

create table permiso (
    codigo      varchar(60) primary key,
    descripcion varchar(200) not null,
    modulo      varchar(40)  not null
);

create table rol (
    id          uuid primary key,
    codigo      varchar(40)  not null unique,
    nombre      varchar(80)  not null,
    descripcion varchar(300),
    sistema     boolean      not null default false,
    version     bigint       not null default 0
);

create table rol_permiso (
    rol_id         uuid        not null references rol (id) on delete cascade,
    permiso_codigo varchar(60) not null references permiso (codigo),
    primary key (rol_id, permiso_codigo)
);

create table usuario (
    id                 uuid primary key,
    dni                varchar(8)   not null unique,
    nombres            varchar(120) not null,
    apellidos          varchar(120) not null,
    correo             varchar(160),
    celular            varchar(9),
    hash_contrasena    varchar(100) not null,
    activo             boolean      not null default true,
    intentos_fallidos  int          not null default 0,
    bloqueado_hasta    timestamptz,
    unidad_organica_id uuid,
    creado_en          timestamptz  not null,
    version            bigint       not null default 0,
    constraint ck_usuario_dni check (dni ~ '^[0-9]{8}$')
);

create table usuario_rol (
    usuario_id uuid not null references usuario (id) on delete cascade,
    rol_id     uuid not null references rol (id),
    primary key (usuario_id, rol_id)
);

create table sesion_refresco (
    id          uuid primary key,
    usuario_id  uuid        not null references usuario (id),
    hash_token  varchar(64) not null unique,
    emitido_en  timestamptz not null,
    expira_en   timestamptz not null,
    revocado_en timestamptz,
    ip          varchar(45)
);
create index ix_sesion_usuario on sesion_refresco (usuario_id);

create table consentimiento (
    id            uuid primary key,
    usuario_id    uuid         not null references usuario (id),
    finalidad     varchar(60)  not null,
    version_texto varchar(20)  not null,
    hash_texto    varchar(64)  not null,
    otorgado_en   timestamptz  not null,
    ip            varchar(45),
    revocado_en   timestamptz
);
create index ix_consentimiento_usuario on consentimiento (usuario_id);

insert into permiso (codigo, descripcion, modulo) values
    ('USUARIO_ADMINISTRAR',      'Crear usuarios y asignar roles',                         'identidad'),
    ('ROL_ADMINISTRAR',          'Crear roles y asignarles permisos',                      'identidad'),
    ('ORGANIZACION_ADMINISTRAR', 'Administrar unidades orgánicas y feriados',              'organizacion'),
    ('TRAMITE_CONFIGURAR',       'Configurar tipos de trámite, estados y transiciones',    'tramite'),
    ('EXPEDIENTE_CREAR',         'Registrar expedientes',                                  'tramite'),
    ('EXPEDIENTE_VER_TODOS',     'Ver todos los expedientes (personal de la entidad)',     'tramite'),
    ('EXPEDIENTE_DERIVAR',       'Derivar y admitir expedientes',                          'tramite'),
    ('EXPEDIENTE_EVALUAR',       'Evaluar, observar y atender expedientes',                'tramite'),
    ('EXPEDIENTE_SUBSANAR',      'Subsanar observaciones de sus propios expedientes',      'tramite'),
    ('CARGO_EMITIR',             'Emitir cargos electrónicos de recepción',                'tramite'),
    ('DOCUMENTO_CARGAR',         'Cargar documentos PDF a expedientes',                    'documento'),
    ('AUDITORIA_CONSULTAR',      'Consultar la bitácora de auditoría',                     'auditoria'),
    ('AUDITORIA_VERIFICAR',      'Verificar la integridad de la cadena de hashes',         'auditoria');

insert into rol (id, codigo, nombre, descripcion, sistema) values
    ('00000000-0000-4000-8000-000000000001', 'POSTULANTE',            'Postulante / ciudadano',      'Persona que inicia trámites o postula', true),
    ('00000000-0000-4000-8000-000000000002', 'MESA_PARTES',           'Mesa de Partes',              'Recepción, registro y derivación',      true),
    ('00000000-0000-4000-8000-000000000003', 'COMITE',                'Comité de Evaluación',        'Evaluación de expedientes',             true),
    ('00000000-0000-4000-8000-000000000004', 'PERSONAL',              'Área de Personal / Escalafón','Resoluciones y escalafón',              true),
    ('00000000-0000-4000-8000-000000000005', 'DIRECTOR',              'Director DRE / UGEL',         'Firma de resoluciones',                 true),
    ('00000000-0000-4000-8000-000000000006', 'AUDITOR',               'Auditor',                     'Control y verificación de la bitácora', true),
    ('00000000-0000-4000-8000-000000000007', 'ADMIN',                 'Administrador',               'Administración del sistema',            true),
    ('00000000-0000-4000-8000-000000000008', 'OPERADOR_ADJUDICACION', 'Operador de adjudicación',    'Adjudicación asistida en sede',         true);

insert into rol_permiso (rol_id, permiso_codigo)
select r.id, p.codigo
from (values
    ('POSTULANTE',  'EXPEDIENTE_CREAR'),
    ('POSTULANTE',  'EXPEDIENTE_SUBSANAR'),
    ('POSTULANTE',  'DOCUMENTO_CARGAR'),
    ('MESA_PARTES', 'EXPEDIENTE_CREAR'),
    ('MESA_PARTES', 'EXPEDIENTE_VER_TODOS'),
    ('MESA_PARTES', 'EXPEDIENTE_DERIVAR'),
    ('MESA_PARTES', 'CARGO_EMITIR'),
    ('MESA_PARTES', 'DOCUMENTO_CARGAR'),
    ('COMITE',      'EXPEDIENTE_VER_TODOS'),
    ('COMITE',      'EXPEDIENTE_EVALUAR'),
    ('COMITE',      'EXPEDIENTE_DERIVAR'),
    ('PERSONAL',    'EXPEDIENTE_VER_TODOS'),
    ('PERSONAL',    'EXPEDIENTE_EVALUAR'),
    ('PERSONAL',    'EXPEDIENTE_DERIVAR'),
    ('DIRECTOR',    'EXPEDIENTE_VER_TODOS'),
    ('DIRECTOR',    'EXPEDIENTE_EVALUAR'),
    ('DIRECTOR',    'AUDITORIA_CONSULTAR'),
    ('AUDITOR',     'EXPEDIENTE_VER_TODOS'),
    ('AUDITOR',     'AUDITORIA_CONSULTAR'),
    ('AUDITOR',     'AUDITORIA_VERIFICAR'),
    ('ADMIN',       'USUARIO_ADMINISTRAR'),
    ('ADMIN',       'ROL_ADMINISTRAR'),
    ('ADMIN',       'ORGANIZACION_ADMINISTRAR'),
    ('ADMIN',       'TRAMITE_CONFIGURAR'),
    ('ADMIN',       'AUDITORIA_CONSULTAR')
) as a (rol, permiso)
join rol r on r.codigo = a.rol
join permiso p on p.codigo = a.permiso;
