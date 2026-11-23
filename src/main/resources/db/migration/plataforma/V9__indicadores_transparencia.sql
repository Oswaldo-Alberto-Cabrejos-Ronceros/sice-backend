-- Insumos de los indicadores: plazo de la etapa en cada movimiento, orden de hitos y vistas de lectura.

alter table movimiento add column vencia_en timestamptz;
alter table hito add column orden int not null default 0;
update hito set orden = 1 where codigo in ('E1', 'RECEPCION');
update hito set orden = 2 where codigo in ('E2', 'ATENCION');
update hito set orden = 3 where codigo = 'E3';
update hito set orden = 4 where codigo = 'E4';
update hito set orden = 5 where codigo = 'E5';
update hito set orden = 6 where codigo = 'E6';

-- Vistas publicadas por el motor de trámites: contrato de lectura para indicadores y datos abiertos.
create view v_expediente_kpi as
select e.id, e.codigo, t.codigo as tipo_tramite, t.nombre as tipo_nombre, s.codigo as estado, s.nombre as estado_nombre,
       s.es_final, e.abierto_en, e.cerrado_en, e.vence_en, e.unidad_actual_id,
       (select count(*) from movimiento m where m.expediente_id = e.id and m.codigo_accion = 'OBSERVAR') as observaciones,
       (select count(*) from evento_auditoria a where a.expediente_id = e.id) as eventos_auditoria
from expediente e
join tipo_tramite t on t.id = e.tipo_tramite_id
join estado s on s.id = e.estado_id;

-- Primera vez que el expediente alcanzó cada hito.
create view v_hito_expediente as
select m.expediente_id, m.hito, min(m.ocurrido_en) as ocurrido_en
from movimiento m where m.hito is not null
group by m.expediente_id, m.hito;

create view v_hito_definicion as
select t.codigo as tipo_tramite, h.codigo, h.nombre, h.orden
from hito h join tipo_tramite t on t.id = h.tipo_tramite_id
where t.activo;

-- Convención: las acciones OBSERVAR y SUBSANAR miden el ciclo de subsanación en cualquier flujo.
create view v_subsanacion as
select o.expediente_id, o.ocurrido_en as observado_en,
       (select min(s.ocurrido_en) from movimiento s
        where s.expediente_id = o.expediente_id and s.codigo_accion = 'SUBSANAR' and s.ocurrido_en > o.ocurrido_en) as subsanado_en
from movimiento o where o.codigo_accion = 'OBSERVAR';

create view v_cumplimiento_plazo as
select m.expediente_id, m.estado_origen, m.vencia_en, m.ocurrido_en
from movimiento m where m.vencia_en is not null;

-- Línea base AS-IS
create table linea_base_expediente (
    id                uuid primary key,
    codigo_referencia varchar(60)  not null unique,
    tipo_tramite      varchar(60)  not null,
    abierto_en        timestamptz  not null,
    cerrado_en        timestamptz,
    observaciones     int          not null default 0,
    dias_subsanacion  numeric(7, 2),
    fuente            varchar(200),
    lote              varchar(64)  not null,
    registrado_por    uuid references usuario (id),
    registrado_en     timestamptz  not null
);
create table linea_base_hito (
    linea_base_id uuid        not null references linea_base_expediente (id) on delete cascade,
    hito          varchar(20) not null,
    ocurrido_en   timestamptz not null,
    primary key (linea_base_id, hito)
);

-- Consultas ciudadanas al portal público (sin datos del visitante)
create table contador_publico (
    fecha    date        not null,
    recurso  varchar(40) not null,
    cantidad bigint      not null default 0,
    primary key (fecha, recurso)
);

insert into permiso (codigo, descripcion, modulo) values
    ('INDICADORES_VER',        'Ver el tablero de indicadores y exportar la ficha', 'indicadores'),
    ('INDICADORES_LINEA_BASE', 'Cargar la línea base del proceso manual (AS-IS)',   'indicadores');

insert into rol_permiso (rol_id, permiso_codigo)
select r.id, a.permiso
from (values
    ('DIRECTOR', 'INDICADORES_VER'),
    ('AUDITOR',  'INDICADORES_VER'),
    ('AUDITOR',  'INDICADORES_LINEA_BASE'),
    ('ADMIN',    'INDICADORES_VER'),
    ('ADMIN',    'INDICADORES_LINEA_BASE'),
    ('COMITE',   'INDICADORES_VER')
) as a (rol, permiso)
join rol r on r.codigo = a.rol;
