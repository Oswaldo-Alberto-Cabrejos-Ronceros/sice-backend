-- Datos de demostración (ficticios): instituciones educativas de la provincia de Ica, convocatoria y plazas.

insert into institucion_educativa (id, codigo_modular, nombre, ugel_id, distrito, latitud, longitud, zona_rural)
select gen_random_uuid(), i.codigo, i.nombre, u.id, i.distrito, i.lat, i.lon, i.rural
from (values
    ('0300001', 'I.E. N.° 22301 San Juan de Dios',          'ICA',                    -14.0678, -75.7286, false),
    ('0300002', 'I.E. N.° 22302 Fe y Alegría',              'PARCONA',                -14.0453, -75.6986, false),
    ('0300003', 'I.E. N.° 22303 Señor de Luren',            'LA TINGUIÑA',            -14.0333, -75.7058, false),
    ('0300004', 'I.E. N.° 22304 José Olaya',                'SUBTANJALLA',            -14.0208, -75.7581, false),
    ('0300005', 'I.E. N.° 22305 Los Aquijes',               'LOS AQUIJES',            -14.0967, -75.6914, false),
    ('0300006', 'I.E. N.° 22306 Pueblo Nuevo',              'PUEBLO NUEVO',           -14.1300, -75.7036, false),
    ('0300007', 'I.E. N.° 22307 Guadalupe',                 'SALAS',                  -13.9886, -75.7717, false),
    ('0300008', 'I.E. N.° 22308 San José de los Molinos',   'SAN JOSE DE LOS MOLINOS',-13.9278, -75.6681, true),
    ('0300009', 'I.E. N.° 22309 Tate',                      'TATE',                   -14.1564, -75.7097, false),
    ('0300010', 'I.E. N.° 22310 Santiago',                  'SANTIAGO',               -14.1867, -75.7136, false),
    ('0300011', 'I.E. N.° 22311 Pachacútec',                'PACHACUTEC',             -14.1592, -75.6942, false),
    ('0300012', 'I.E. N.° 22312 Ocucaje',                   'OCUCAJE',                -14.3492, -75.6714, true),
    ('0300013', 'I.E. N.° 22313 Yauca del Rosario',         'YAUCA DEL ROSARIO',      -14.0667, -75.4833, true),
    ('0300014', 'I.E. N.° 22314 San Juan Bautista',         'SAN JUAN BAUTISTA',      -14.0117, -75.7356, false)
) as i (codigo, nombre, distrito, lat, lon, rural)
cross join unidad_organica u where u.codigo = 'UGEL-ICA';

insert into convocatoria (id, codigo, nombre, anio, fase, nota_minima, peso_examen, peso_expediente, bonif_discapacidad,
                          bonif_ffaa, sedes_examen, fecha_examen, plazo_reclamos_cantidad, plazo_reclamos_unidad,
                          duracion_turno_min, tiempo_confirmacion_seg, turnos_simultaneos, traslado_min, traslado_max,
                          creado_en)
values ('40000000-0000-4000-8000-000000000001', 'NOM-ICA-2026', 'Concurso de Nombramiento Docente 2026 - DRE Ica', 2026,
        'INSCRIPCION', 60, 0.70, 0.30, 15, 10,
        '["I.E. Abraham Valdelomar - Ica","I.E. San Luis Gonzaga - Ica"]', '2026-11-29 08:00:00-05', 0, 'HORAS',
        10, 120, 2, 0, 45, now());

insert into plaza (id, convocatoria_id, codigo_plaza, institucion_id, nivel, modalidad, especialidad, tipos, lengua_requerida, estado)
select gen_random_uuid(), '40000000-0000-4000-8000-000000000001', p.codigo, i.id, p.nivel, 'EBR', p.especialidad, p.tipos, p.lengua, 'VACANTE'
from (values
    ('1101001', '0300001', 'PRIMARIA',   'EDUCACION PRIMARIA',   '',    null),
    ('1101002', '0300002', 'PRIMARIA',   'EDUCACION PRIMARIA',   '',    null),
    ('1101003', '0300003', 'PRIMARIA',   'EDUCACION PRIMARIA',   '',    null),
    ('1101004', '0300006', 'PRIMARIA',   'EDUCACION PRIMARIA',   '',    null),
    ('1101005', '0300013', 'PRIMARIA',   'EDUCACION PRIMARIA',   'EIB', 'QUECHUA'),
    ('1102001', '0300004', 'SECUNDARIA', 'MATEMATICA',           '',    null),
    ('1102002', '0300005', 'SECUNDARIA', 'MATEMATICA',           '',    null),
    ('1102003', '0300010', 'SECUNDARIA', 'MATEMATICA',           '',    null),
    ('1103001', '0300007', 'SECUNDARIA', 'COMUNICACION',         '',    null),
    ('1103002', '0300009', 'SECUNDARIA', 'COMUNICACION',         '',    null),
    ('1103003', '0300014', 'SECUNDARIA', 'COMUNICACION',         '',    null),
    ('1104001', '0300011', 'INICIAL',    'EDUCACION INICIAL',    '',    null),
    ('1104002', '0300001', 'INICIAL',    'EDUCACION INICIAL',    '',    null),
    ('1104003', '0300008', 'INICIAL',    'EDUCACION INICIAL',    '',    null),
    ('1105001', '0300002', 'SECUNDARIA', 'CIENCIA Y TECNOLOGIA', '',    null),
    ('1105002', '0300012', 'SECUNDARIA', 'CIENCIA Y TECNOLOGIA', '',    null),
    ('1106001', '0300003', 'SECUNDARIA', 'EDUCACION RELIGIOSA',  'RELIGIOSA', null)
) as p (codigo, ie, nivel, especialidad, tipos, lengua)
join institucion_educativa i on i.codigo_modular = p.ie;
