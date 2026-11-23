-- Proceso 1: nombramiento docente (TO-BE). Tablas propias del concurso y configuración del flujo en el motor.

create table convocatoria (
    id                        uuid primary key,
    codigo                    varchar(30)   not null unique,
    nombre                    varchar(200)  not null,
    anio                      int           not null,
    fase                      varchar(15)   not null,
    nota_minima               numeric(5, 2) not null,
    peso_examen               numeric(4, 2) not null,
    peso_expediente           numeric(4, 2) not null,
    bonif_discapacidad        numeric(5, 2) not null,
    bonif_ffaa                numeric(5, 2) not null,
    sedes_examen              text          not null,
    fecha_examen              timestamptz,
    plazo_reclamos_cantidad   int           not null,
    plazo_reclamos_unidad     varchar(12)   not null,
    reclamos_hasta            timestamptz,
    duracion_turno_min        int           not null,
    tiempo_confirmacion_seg   int           not null,
    turnos_simultaneos        int           not null,
    traslado_min              int           not null,
    traslado_max              int           not null,
    inicio_adjudicacion       timestamptz,
    adjudicacion_iniciada_en  timestamptz,
    creado_en                 timestamptz   not null,
    version                   bigint        not null default 0
);

create table institucion_educativa (
    id             uuid primary key,
    codigo_modular varchar(10)  not null unique,
    nombre         varchar(200) not null,
    ugel_id        uuid         not null references unidad_organica (id),
    distrito       varchar(80)  not null,
    latitud        double precision not null,
    longitud       double precision not null,
    zona_rural     boolean      not null default false
);

create table plaza (
    id               uuid primary key,
    convocatoria_id  uuid        not null references convocatoria (id),
    codigo_plaza     varchar(20) not null,
    institucion_id   uuid        not null references institucion_educativa (id),
    nivel            varchar(20) not null,
    modalidad        varchar(10) not null,
    especialidad     varchar(80) not null,
    tipos            varchar(40) not null default '',
    lengua_requerida varchar(40),
    estado           varchar(12) not null,
    version          bigint      not null default 0,
    unique (convocatoria_id, codigo_plaza)
);
create index ix_plaza_convocatoria_estado on plaza (convocatoria_id, estado);

create table postulacion (
    id                          uuid primary key,
    convocatoria_id             uuid          not null references convocatoria (id),
    usuario_id                  uuid          not null references usuario (id),
    expediente_id               uuid unique references expediente (id),
    codigo_expediente           varchar(30) unique,
    estado_expediente           varchar(40),
    dni                         varchar(8)    not null,
    nombres                     varchar(120)  not null,
    apellidos                   varchar(120)  not null,
    fecha_nacimiento            date,
    domicilio                   varchar(300),
    latitud                     double precision not null,
    longitud                    double precision not null,
    celular                     varchar(9)    not null,
    correo                      varchar(160)  not null,
    institucion_formacion       varchar(200)  not null,
    anio_egreso                 int           not null,
    especialidad                varchar(80)   not null,
    nivel                       varchar(20)   not null,
    modalidad                   varchar(10)   not null,
    ugel_id                     uuid          not null references unidad_organica (id),
    tipos_plaza                 varchar(40)   not null default '',
    discapacidad                boolean       not null default false,
    licenciado_ffaa             boolean       not null default false,
    declaracion_firmada_en      timestamptz   not null,
    sede_examen                 varchar(150),
    fecha_examen                timestamptz,
    asistio_examen_en           timestamptz,
    puntaje_examen              numeric(6, 3),
    puntaje_expediente          numeric(6, 3),
    verificacion_estado         varchar(12)   not null,
    verificacion_actualizada_en timestamptz,
    inscrito_en                 timestamptz   not null,
    version                     bigint        not null default 0,
    unique (convocatoria_id, usuario_id),
    unique (convocatoria_id, dni)
);
create index ix_postulacion_estado on postulacion (convocatoria_id, estado_expediente);

create table verificacion_documento (
    id                   uuid primary key,
    postulacion_id       uuid        not null references postulacion (id),
    requisito_codigo     varchar(40) not null,
    version_documento_id uuid        not null references version_documento (id),
    servicio             varchar(20) not null,
    resultado            varchar(10) not null,
    detalle              varchar(500),
    verificado_en        timestamptz not null
);
create index ix_verificacion_postulacion on verificacion_documento (postulacion_id, verificado_en desc);

create table alerta (
    id               uuid primary key,
    postulacion_id   uuid         not null references postulacion (id),
    tipo             varchar(30)  not null,
    severidad        varchar(10)  not null,
    requisito_codigo varchar(40),
    detalle          varchar(500) not null,
    estado           varchar(12)  not null,
    creada_en        timestamptz  not null,
    decidido_por     uuid references usuario (id),
    decidido_en      timestamptz,
    motivo_decision  varchar(1000)
);
create index ix_alerta_postulacion on alerta (postulacion_id, estado);

create table observacion_documento (
    id               uuid primary key,
    postulacion_id   uuid          not null references postulacion (id),
    requisito_codigo varchar(40)   not null,
    descripcion      varchar(1000) not null,
    estado           varchar(12)   not null,
    creada_por       uuid          not null references usuario (id),
    creada_en        timestamptz   not null,
    notificada_en    timestamptz,
    plazo_hasta      timestamptz,
    subsanada_en     timestamptz
);
create index ix_observacion_postulacion on observacion_documento (postulacion_id, estado);

create table vinculo_declarado (
    id           uuid primary key,
    miembro_id   uuid        not null references usuario (id),
    dni_pariente varchar(8),
    apellidos    varchar(120),
    parentesco   varchar(60) not null,
    declarado_en timestamptz not null
);

create table cuadro_meritos (
    id              uuid primary key,
    convocatoria_id uuid        not null references convocatoria (id),
    tipo            varchar(12) not null,
    publicado_en    timestamptz not null,
    publicado_por   uuid references usuario (id),
    hash            varchar(64) not null
);

create table orden_merito (
    id                 uuid primary key,
    cuadro_id          uuid          not null references cuadro_meritos (id),
    postulacion_id     uuid          not null references postulacion (id),
    puesto             int           not null,
    puntaje_examen     numeric(7, 3) not null,
    puntaje_expediente numeric(7, 3) not null,
    bonificacion_pct   numeric(5, 2) not null,
    puntaje_total      numeric(8, 3) not null,
    unique (cuadro_id, puesto),
    unique (cuadro_id, postulacion_id)
);

create table reclamo (
    id                            uuid primary key,
    postulacion_id                uuid          not null references postulacion (id),
    cuadro_id                     uuid          not null references cuadro_meritos (id),
    fundamento                    varchar(3000) not null,
    estado                        varchar(12)   not null,
    presentado_en                 timestamptz   not null,
    respuesta                     varchar(3000),
    resuelto_por                  uuid references usuario (id),
    resuelto_en                   timestamptz,
    puntaje_expediente_corregido  numeric(6, 3),
    unique (postulacion_id, cuadro_id)
);

create table turno_adjudicacion (
    id               uuid primary key,
    convocatoria_id  uuid        not null references convocatoria (id),
    postulacion_id   uuid        not null unique references postulacion (id),
    puesto           int         not null,
    inicio_estimado  timestamptz not null,
    inicio           timestamptz,
    fin              timestamptz,
    estado           varchar(15) not null,
    modalidad        varchar(10),
    operador_id      uuid references usuario (id),
    version          bigint      not null default 0
);
create index ix_turno_convocatoria on turno_adjudicacion (convocatoria_id, estado, puesto);

create table reserva_plaza (
    id             uuid primary key,
    plaza_id       uuid        not null references plaza (id),
    postulacion_id uuid        not null references postulacion (id),
    turno_id       uuid        not null references turno_adjudicacion (id),
    reservada_en   timestamptz not null,
    expira_en      timestamptz not null,
    estado         varchar(12) not null,
    modalidad      varchar(10) not null,
    actor_id       uuid        not null references usuario (id)
);
-- Segunda barrera: una sola reserva activa por plaza y por postulante.
create unique index ux_reserva_activa_plaza on reserva_plaza (plaza_id) where estado = 'ACTIVA';
create unique index ux_reserva_activa_postulante on reserva_plaza (postulacion_id) where estado = 'ACTIVA';
create index ix_reserva_vencimiento on reserva_plaza (expira_en) where estado = 'ACTIVA';

create table adjudicacion (
    id                     uuid primary key,
    convocatoria_id        uuid        not null references convocatoria (id),
    plaza_id               uuid        not null references plaza (id),
    postulacion_id         uuid        not null references postulacion (id),
    adjudicada_en          timestamptz not null,
    tiempo_traslado_min    int         not null,
    modalidad              varchar(10) not null,
    operador_id            uuid references usuario (id),
    vigente                boolean     not null default true,
    acta_numero            varchar(30) unique,
    acta_version_id        uuid references version_documento (id),
    acta_sha256            varchar(64),
    acta_firmada_en        timestamptz,
    conformidad_presencial boolean     not null default false
);
-- Última barrera contra la doble adjudicación: una plaza y un docente solo pueden tener una adjudicación vigente.
create unique index ux_adjudicacion_plaza on adjudicacion (plaza_id) where vigente;
create unique index ux_adjudicacion_postulacion on adjudicacion (postulacion_id) where vigente;

create sequence seq_acta_adjudicacion;
create sequence seq_resolucion;

create table resolucion (
    id                      uuid primary key,
    adjudicacion_id         uuid        not null unique references adjudicacion (id),
    numero                  varchar(30) not null unique,
    estado                  varchar(12) not null,
    proyecto_version_id     uuid references version_documento (id),
    proyectada_por          uuid references usuario (id),
    proyectada_en           timestamptz,
    observacion             varchar(2000),
    version_id              uuid references version_documento (id),
    sha256                  varchar(64),
    firmada_por             uuid references usuario (id),
    firmada_en              timestamptz,
    certificado_serie       varchar(40),
    publicada_en            timestamptz,
    escalafon_codigo        varchar(40),
    escalafon_registrado_en timestamptz,
    version                 bigint      not null default 0
);

create table toma_posesion (
    id              uuid primary key,
    resolucion_id   uuid        not null unique references resolucion (id),
    fecha_asuncion  date        not null,
    acta_version_id uuid        not null references version_documento (id),
    sha256          varchar(64) not null,
    firmada_en      timestamptz not null
);

-- ------------------------------------------------------------------ permisos y roles
insert into permiso (codigo, descripcion, modulo) values
    ('NOMBRAMIENTO_POSTULAR',              'Inscribirse, presentar y subsanar el expediente, reclamar y adjudicar', 'nombramiento'),
    ('NOMBRAMIENTO_GESTIONAR',             'Gestionar convocatorias, plazas, cuadros de méritos y adjudicación',    'nombramiento'),
    ('NOMBRAMIENTO_RESULTADOS',            'Registrar asistencia y resultados del examen',                           'nombramiento'),
    ('NOMBRAMIENTO_VERIFICAR',             'Verificar expedientes, decidir alertas, observar y resolver reclamos',   'nombramiento'),
    ('NOMBRAMIENTO_ADJUDICACION_ASISTIDA', 'Operar la adjudicación asistida en sede',                                 'nombramiento'),
    ('NOMBRAMIENTO_RESOLUCION_PROYECTAR',  'Proyectar resoluciones de nombramiento',                                 'nombramiento'),
    ('NOMBRAMIENTO_RESOLUCION_FIRMAR',     'Firmar digitalmente resoluciones de nombramiento',                       'nombramiento'),
    ('NOMBRAMIENTO_ESCALAFON',             'Registrar nombramientos en el escalafón',                                'nombramiento');

insert into rol_permiso (rol_id, permiso_codigo)
select r.id, a.permiso
from (values
    ('POSTULANTE',            'NOMBRAMIENTO_POSTULAR'),
    ('COMITE',                'NOMBRAMIENTO_GESTIONAR'),
    ('COMITE',                'NOMBRAMIENTO_RESULTADOS'),
    ('COMITE',                'NOMBRAMIENTO_VERIFICAR'),
    ('COMITE',                'NOMBRAMIENTO_ADJUDICACION_ASISTIDA'),
    ('OPERADOR_ADJUDICACION', 'NOMBRAMIENTO_ADJUDICACION_ASISTIDA'),
    ('OPERADOR_ADJUDICACION', 'EXPEDIENTE_VER_TODOS'),
    ('PERSONAL',              'NOMBRAMIENTO_RESOLUCION_PROYECTAR'),
    ('PERSONAL',              'NOMBRAMIENTO_ESCALAFON'),
    ('DIRECTOR',              'NOMBRAMIENTO_RESOLUCION_FIRMAR')
) as a (rol, permiso)
join rol r on r.codigo = a.rol;

-- ------------------------------------------------------------------ flujo en el motor
insert into tipo_tramite (id, codigo, version, nombre, sigla, descripcion, activo, unidad_inicial_id,
                          permite_inicio_ciudadano, creado_en)
select '30000000-0000-4000-8000-000000000001', 'NOMBRAMIENTO_DOCENTE', 1, 'Nombramiento docente', 'ND',
       'Concurso público de nombramiento docente (TO-BE). Las postulaciones se inician desde el módulo de nombramiento.',
       true, u.id, false, now()
from unidad_organica u where u.codigo = 'DREI-PER';

insert into estado (id, tipo_tramite_id, codigo, nombre, es_inicial, es_final, publico, atiende_solicitante, orden,
                    plazo_cantidad, plazo_unidad, plazo_alerta_previa) values
    ('31000000-0000-4000-8000-000000000001', '30000000-0000-4000-8000-000000000001', 'REGISTRO',              'Registro de inscripción',       true,  false, false, true,  0,  null, null,      null),
    ('31000000-0000-4000-8000-000000000002', '30000000-0000-4000-8000-000000000001', 'INSCRITO',              'Inscrito',                      false, false, true,  false, 1,  null, null,      null),
    ('31000000-0000-4000-8000-000000000003', '30000000-0000-4000-8000-000000000001', 'NO_APROBO',             'No aprobó el examen',           false, true,  true,  false, 2,  null, null,      null),
    ('31000000-0000-4000-8000-000000000004', '30000000-0000-4000-8000-000000000001', 'EXPEDIENTE_HABILITADO', 'Expediente digital habilitado', false, false, true,  true,  3,  5,    'HABILES', 1),
    ('31000000-0000-4000-8000-000000000005', '30000000-0000-4000-8000-000000000001', 'NO_PRESENTO',           'No presentó expediente',        false, true,  true,  false, 4,  null, null,      null),
    ('31000000-0000-4000-8000-000000000006', '30000000-0000-4000-8000-000000000001', 'EN_VERIFICACION',       'En verificación',               false, false, true,  false, 5,  5,    'HABILES', 1),
    ('31000000-0000-4000-8000-000000000007', '30000000-0000-4000-8000-000000000001', 'OBSERVADO',             'Observado',                     false, false, true,  true,  6,  2,    'HABILES', 1),
    ('31000000-0000-4000-8000-000000000008', '30000000-0000-4000-8000-000000000001', 'VERIFICADO',            'Expediente conforme',           false, false, true,  false, 7,  null, null,      null),
    ('31000000-0000-4000-8000-000000000009', '30000000-0000-4000-8000-000000000001', 'NO_APTO',               'No apto',                       false, true,  true,  false, 8,  null, null,      null),
    ('31000000-0000-4000-8000-000000000010', '30000000-0000-4000-8000-000000000001', 'APTO_ADJUDICACION',     'Apto para adjudicación',        false, false, true,  false, 9,  null, null,      null),
    ('31000000-0000-4000-8000-000000000011', '30000000-0000-4000-8000-000000000001', 'SIN_PLAZA',             'Sin plaza adjudicada',          false, true,  true,  false, 10, null, null,      null),
    ('31000000-0000-4000-8000-000000000012', '30000000-0000-4000-8000-000000000001', 'ADJUDICADO',            'Plaza adjudicada',              false, false, true,  false, 11, 5,    'HABILES', 1),
    ('31000000-0000-4000-8000-000000000013', '30000000-0000-4000-8000-000000000001', 'RESOLUCION_EMITIDA',    'Resolución emitida',            false, false, true,  true,  12, 5,    'HABILES', 1),
    ('31000000-0000-4000-8000-000000000014', '30000000-0000-4000-8000-000000000001', 'NOMBRADO',              'Nombrado',                      false, true,  true,  false, 13, null, null,      null);

insert into hito (id, tipo_tramite_id, codigo, nombre) values
    ('32000000-0000-4000-8000-000000000001', '30000000-0000-4000-8000-000000000001', 'E1', 'Inscripción'),
    ('32000000-0000-4000-8000-000000000002', '30000000-0000-4000-8000-000000000001', 'E2', 'Resultados del examen'),
    ('32000000-0000-4000-8000-000000000003', '30000000-0000-4000-8000-000000000001', 'E3', 'Expediente presentado'),
    ('32000000-0000-4000-8000-000000000004', '30000000-0000-4000-8000-000000000001', 'E4', 'Expediente verificado'),
    ('32000000-0000-4000-8000-000000000005', '30000000-0000-4000-8000-000000000001', 'E5', 'Adjudicación'),
    ('32000000-0000-4000-8000-000000000006', '30000000-0000-4000-8000-000000000001', 'E6', 'Resolución y toma de posesión');

insert into transicion (id, tipo_tramite_id, origen_id, destino_id, codigo_accion, nombre, permiso_requerido,
                        solo_solicitante, requiere_checklist_completo, requiere_comentario, emite_cargo, hito_id, orden)
select gen_random_uuid(), '30000000-0000-4000-8000-000000000001', o.id, d.id, t.accion, t.nombre, t.permiso,
       t.solo, t.checklist, t.comentario, t.cargo, h.id, t.orden
from (values
    ('INSCRIBIR',              'REGISTRO',              'INSCRITO',              'Enviar inscripción',                 'NOMBRAMIENTO_POSTULAR',   true,  false, false, false, 'E1', 0),
    ('PUBLICAR_APROBADO',      'INSCRITO',              'EXPEDIENTE_HABILITADO', 'Publicar resultado: aprobado',       'NOMBRAMIENTO_RESULTADOS', false, false, false, false, 'E2', 1),
    ('PUBLICAR_DESAPROBADO',   'INSCRITO',              'NO_APROBO',             'Publicar resultado: no aprobado',    'NOMBRAMIENTO_RESULTADOS', false, false, false, false, 'E2', 2),
    ('PRESENTAR_EXPEDIENTE',   'EXPEDIENTE_HABILITADO', 'EN_VERIFICACION',       'Presentar por Mesa de Partes virtual','NOMBRAMIENTO_POSTULAR',  true,  true,  false, true,  'E3', 3),
    ('DECLARAR_NO_PRESENTADO', 'EXPEDIENTE_HABILITADO', 'NO_PRESENTO',           'Cerrar por no presentación',         'SISTEMA',                 false, false, false, false, null, 4),
    ('OBSERVAR',               'EN_VERIFICACION',       'OBSERVADO',             'Observar con plazo',                 'NOMBRAMIENTO_VERIFICAR',  false, false, true,  false, null, 5),
    ('SUBSANAR',               'OBSERVADO',             'EN_VERIFICACION',       'Enviar subsanación',                 'NOMBRAMIENTO_POSTULAR',   true,  true,  false, true,  null, 6),
    ('DECLARAR_CONFORME',      'EN_VERIFICACION',       'VERIFICADO',            'Declarar conforme',                  'NOMBRAMIENTO_VERIFICAR',  false, false, true,  false, 'E4', 7),
    ('DECLARAR_NO_APTO',       'EN_VERIFICACION',       'NO_APTO',               'Declarar no apto',                   'NOMBRAMIENTO_VERIFICAR',  false, false, true,  false, 'E4', 8),
    ('DECLARAR_NO_APTO',       'OBSERVADO',             'NO_APTO',               'Declarar no apto (no subsanó)',      'NOMBRAMIENTO_VERIFICAR',  false, false, true,  false, 'E4', 9),
    ('HABILITAR_ADJUDICACION', 'VERIFICADO',            'APTO_ADJUDICACION',     'Habilitar para adjudicación',        'SISTEMA',                 false, false, false, false, null, 10),
    ('ADJUDICAR',              'APTO_ADJUDICACION',     'ADJUDICADO',            'Registrar adjudicación',             'SISTEMA',                 false, false, false, false, 'E5', 11),
    ('REGISTRAR_SIN_PLAZA',    'APTO_ADJUDICACION',     'SIN_PLAZA',             'Registrar sin plaza',                'SISTEMA',                 false, false, false, false, null, 12),
    ('FIRMAR_RESOLUCION',      'ADJUDICADO',            'RESOLUCION_EMITIDA',    'Registrar resolución firmada',       'SISTEMA',                 false, false, false, false, null, 13),
    ('TOMAR_POSESION',         'RESOLUCION_EMITIDA',    'NOMBRADO',              'Registrar toma de posesión',         'SISTEMA',                 false, false, false, false, 'E6', 14)
) as t (accion, origen, destino, nombre, permiso, solo, checklist, comentario, cargo, hito, orden)
join estado o on o.codigo = t.origen and o.tipo_tramite_id = '30000000-0000-4000-8000-000000000001'
join estado d on d.codigo = t.destino and d.tipo_tramite_id = '30000000-0000-4000-8000-000000000001'
left join hito h on h.codigo = t.hito and h.tipo_tramite_id = '30000000-0000-4000-8000-000000000001';

-- Checklist dinámico según la plaza (atributos tipoPlaza, discapacidad y licenciadoFfaa del ProveedorAtributos).
insert into requisito_documental (id, tipo_tramite_id, codigo, nombre, descripcion, obligatorio, condicion, orden,
                                  servicio_verificacion) values
    (gen_random_uuid(), '30000000-0000-4000-8000-000000000001', 'FUT', 'Formulario Único de Trámite (FUT)', 'Se genera prellenado y se firma en línea.', true, null, 0, null),
    (gen_random_uuid(), '30000000-0000-4000-8000-000000000001', 'DECLARACIONES_JURADAS', 'Declaraciones juradas', 'Veracidad, no inhabilitación, no sanciones e incompatibilidad. Se firman en línea.', true, null, 1, null),
    (gen_random_uuid(), '30000000-0000-4000-8000-000000000001', 'DNI', 'Documento Nacional de Identidad', 'Copia legible de ambas caras.', true, null, 2, 'RENIEC'),
    (gen_random_uuid(), '30000000-0000-4000-8000-000000000001', 'TITULO', 'Título profesional pedagógico', 'Título de profesor o licenciado en educación.', true, null, 3, 'SUNEDU'),
    (gen_random_uuid(), '30000000-0000-4000-8000-000000000001', 'CERTIFICADO_ESTUDIOS', 'Constancia o certificado de estudios', null, true, null, 4, 'MINEDU'),
    (gen_random_uuid(), '30000000-0000-4000-8000-000000000001', 'SEGUNDA_ESPECIALIDAD', 'Títulos de segunda especialidad y resoluciones', 'Solo si los tiene.', false, null, 5, 'MINEDU'),
    (gen_random_uuid(), '30000000-0000-4000-8000-000000000001', 'CERTIFICADO_SALUD', 'Certificado de salud', 'Emitido por un establecimiento del MINSA o EsSalud, vigente.', true, null, 6, 'MINSA'),
    (gen_random_uuid(), '30000000-0000-4000-8000-000000000001', 'ANTECEDENTES_PENALES', 'Certificado de antecedentes penales', null, true, null, 7, 'PNP_PJ'),
    (gen_random_uuid(), '30000000-0000-4000-8000-000000000001', 'LENGUA_MATERNA', 'Constancia de dominio de lengua originaria y cultura local', 'Plazas de Educación Intercultural Bilingüe.', true, '{"atributo": "tipoPlaza", "contiene": "EIB"}', 8, null),
    (gen_random_uuid(), '30000000-0000-4000-8000-000000000001', 'APROBACION_ECLESIASTICA', 'Aprobación eclesiástica (carta del obispo u ODEC)', 'Plazas de Educación Religiosa.', true, '{"atributo": "tipoPlaza", "contiene": "RELIGIOSA"}', 9, null),
    (gen_random_uuid(), '30000000-0000-4000-8000-000000000001', 'PARTIDA_NACIMIENTO', 'Partida de nacimiento (peruano de nacimiento)', 'Plazas en zona de frontera.', true, '{"atributo": "tipoPlaza", "contiene": "FRONTERA"}', 10, 'RENIEC'),
    (gen_random_uuid(), '30000000-0000-4000-8000-000000000001', 'CONADIS', 'Certificado de discapacidad (CONADIS)', 'Para la bonificación del 15 %.', true, '{"atributo": "discapacidad", "igual": true}', 11, null),
    (gen_random_uuid(), '30000000-0000-4000-8000-000000000001', 'LICENCIA_FFAA', 'Constancia de licenciado de las Fuerzas Armadas', 'Para la bonificación del 10 %.', true, '{"atributo": "licenciadoFfaa", "igual": true}', 12, null);
