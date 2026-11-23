-- Unidades orgánicas de la DRE Ica y sus UGEL, y calendario de feriados para el cómputo de plazos hábiles.

create table unidad_organica (
    id       uuid primary key,
    codigo   varchar(30)  not null unique,
    nombre   varchar(150) not null,
    tipo     varchar(10)  not null check (tipo in ('DRE', 'UGEL', 'OFICINA')),
    padre_id uuid references unidad_organica (id),
    activa   boolean      not null default true
);

create table feriado (
    id          uuid primary key,
    fecha       date         not null unique,
    descripcion varchar(120) not null,
    ambito      varchar(10)  not null check (ambito in ('NACIONAL', 'REGIONAL'))
);

alter table usuario
    add constraint fk_usuario_unidad foreign key (unidad_organica_id) references unidad_organica (id);

insert into unidad_organica (id, codigo, nombre, tipo, padre_id) values
    ('10000000-0000-4000-8000-000000000001', 'DREI', 'Dirección Regional de Educación de Ica', 'DRE', null);

insert into unidad_organica (id, codigo, nombre, tipo, padre_id) values
    (gen_random_uuid(), 'DREI-MP',  'Mesa de Partes - DRE Ica',                       'OFICINA', '10000000-0000-4000-8000-000000000001'),
    (gen_random_uuid(), 'DREI-DIR', 'Dirección Regional',                             'OFICINA', '10000000-0000-4000-8000-000000000001'),
    (gen_random_uuid(), 'DREI-PER', 'Área de Personal y Escalafón',                   'OFICINA', '10000000-0000-4000-8000-000000000001'),
    (gen_random_uuid(), 'DREI-OTI', 'Oficina de Tecnologías de la Información',       'OFICINA', '10000000-0000-4000-8000-000000000001'),
    (gen_random_uuid(), 'DREI-OCI', 'Órgano de Control Institucional',                'OFICINA', '10000000-0000-4000-8000-000000000001'),
    (gen_random_uuid(), 'UGEL-ICA',     'UGEL Ica',     'UGEL', '10000000-0000-4000-8000-000000000001'),
    (gen_random_uuid(), 'UGEL-CHINCHA', 'UGEL Chincha', 'UGEL', '10000000-0000-4000-8000-000000000001'),
    (gen_random_uuid(), 'UGEL-PISCO',   'UGEL Pisco',   'UGEL', '10000000-0000-4000-8000-000000000001'),
    (gen_random_uuid(), 'UGEL-NASCA',   'UGEL Nasca',   'UGEL', '10000000-0000-4000-8000-000000000001'),
    (gen_random_uuid(), 'UGEL-PALPA',   'UGEL Palpa',   'UGEL', '10000000-0000-4000-8000-000000000001');

insert into feriado (id, fecha, descripcion, ambito) values
    (gen_random_uuid(), '2026-01-01', 'Año Nuevo',                                'NACIONAL'),
    (gen_random_uuid(), '2026-04-02', 'Jueves Santo',                             'NACIONAL'),
    (gen_random_uuid(), '2026-04-03', 'Viernes Santo',                            'NACIONAL'),
    (gen_random_uuid(), '2026-05-01', 'Día del Trabajo',                          'NACIONAL'),
    (gen_random_uuid(), '2026-06-07', 'Batalla de Arica y Día de la Bandera',     'NACIONAL'),
    (gen_random_uuid(), '2026-06-29', 'San Pedro y San Pablo',                    'NACIONAL'),
    (gen_random_uuid(), '2026-07-23', 'Día de la Fuerza Aérea del Perú',          'NACIONAL'),
    (gen_random_uuid(), '2026-07-28', 'Fiestas Patrias',                          'NACIONAL'),
    (gen_random_uuid(), '2026-07-29', 'Fiestas Patrias',                          'NACIONAL'),
    (gen_random_uuid(), '2026-08-06', 'Batalla de Junín',                         'NACIONAL'),
    (gen_random_uuid(), '2026-08-30', 'Santa Rosa de Lima',                       'NACIONAL'),
    (gen_random_uuid(), '2026-10-08', 'Combate de Angamos',                       'NACIONAL'),
    (gen_random_uuid(), '2026-11-01', 'Día de Todos los Santos',                  'NACIONAL'),
    (gen_random_uuid(), '2026-12-08', 'Inmaculada Concepción',                    'NACIONAL'),
    (gen_random_uuid(), '2026-12-09', 'Batalla de Ayacucho',                      'NACIONAL'),
    (gen_random_uuid(), '2026-12-25', 'Navidad',                                  'NACIONAL'),
    (gen_random_uuid(), '2027-01-01', 'Año Nuevo',                                'NACIONAL'),
    (gen_random_uuid(), '2027-03-25', 'Jueves Santo',                             'NACIONAL'),
    (gen_random_uuid(), '2027-03-26', 'Viernes Santo',                            'NACIONAL'),
    (gen_random_uuid(), '2027-05-01', 'Día del Trabajo',                          'NACIONAL'),
    (gen_random_uuid(), '2027-06-07', 'Batalla de Arica y Día de la Bandera',     'NACIONAL'),
    (gen_random_uuid(), '2027-06-29', 'San Pedro y San Pablo',                    'NACIONAL'),
    (gen_random_uuid(), '2027-07-23', 'Día de la Fuerza Aérea del Perú',          'NACIONAL'),
    (gen_random_uuid(), '2027-07-28', 'Fiestas Patrias',                          'NACIONAL'),
    (gen_random_uuid(), '2027-07-29', 'Fiestas Patrias',                          'NACIONAL'),
    (gen_random_uuid(), '2027-08-06', 'Batalla de Junín',                         'NACIONAL'),
    (gen_random_uuid(), '2027-08-30', 'Santa Rosa de Lima',                       'NACIONAL'),
    (gen_random_uuid(), '2027-10-08', 'Combate de Angamos',                       'NACIONAL'),
    (gen_random_uuid(), '2027-11-01', 'Día de Todos los Santos',                  'NACIONAL'),
    (gen_random_uuid(), '2027-12-08', 'Inmaculada Concepción',                    'NACIONAL'),
    (gen_random_uuid(), '2027-12-09', 'Batalla de Ayacucho',                      'NACIONAL'),
    (gen_random_uuid(), '2027-12-25', 'Navidad',                                  'NACIONAL');
