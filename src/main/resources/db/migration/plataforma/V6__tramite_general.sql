-- Trámite documentario general (Mesa de Partes virtual). Sirve como flujo base y de demostración
-- del motor mientras se incorporan procesos específicos como el nombramiento docente.

insert into tipo_tramite (id, codigo, version, nombre, sigla, descripcion, activo, unidad_inicial_id,
                          permite_inicio_ciudadano, creado_en)
select '20000000-0000-4000-8000-000000000001', 'TRAMITE_GENERAL', 1, 'Trámite documentario general', 'TG',
       'Solicitudes presentadas por la Mesa de Partes virtual de la DRE Ica.', true, u.id, true, now()
from unidad_organica u where u.codigo = 'DREI-MP';

insert into estado (id, tipo_tramite_id, codigo, nombre, es_inicial, es_final, publico, atiende_solicitante,
                    orden, plazo_cantidad, plazo_unidad, plazo_alerta_previa) values
    ('21000000-0000-4000-8000-000000000001', '20000000-0000-4000-8000-000000000001', 'EN_PREPARACION', 'En preparación', true,  false, false, true,  0, 5,    'HABILES', 1),
    ('21000000-0000-4000-8000-000000000002', '20000000-0000-4000-8000-000000000001', 'PRESENTADO',     'Presentado',     false, false, true,  false, 1, 1,    'HABILES', 0),
    ('21000000-0000-4000-8000-000000000003', '20000000-0000-4000-8000-000000000001', 'EN_EVALUACION',  'En evaluación',  false, false, true,  false, 2, 5,    'HABILES', 1),
    ('21000000-0000-4000-8000-000000000004', '20000000-0000-4000-8000-000000000001', 'OBSERVADO',      'Observado',      false, false, true,  true,  3, 2,    'HABILES', 1),
    ('21000000-0000-4000-8000-000000000005', '20000000-0000-4000-8000-000000000001', 'ATENDIDO',       'Atendido',       false, true,  true,  false, 4, null, null,      null),
    ('21000000-0000-4000-8000-000000000006', '20000000-0000-4000-8000-000000000001', 'ARCHIVADO',      'Archivado',      false, true,  true,  false, 5, null, null,      null);

insert into hito (id, tipo_tramite_id, codigo, nombre) values
    ('22000000-0000-4000-8000-000000000001', '20000000-0000-4000-8000-000000000001', 'RECEPCION', 'Recepción del expediente'),
    ('22000000-0000-4000-8000-000000000002', '20000000-0000-4000-8000-000000000001', 'ATENCION',  'Atención del expediente');

insert into transicion (id, tipo_tramite_id, origen_id, destino_id, codigo_accion, nombre, permiso_requerido,
                        solo_solicitante, requiere_checklist_completo, requiere_comentario, emite_cargo, hito_id, orden) values
    (gen_random_uuid(), '20000000-0000-4000-8000-000000000001', '21000000-0000-4000-8000-000000000001', '21000000-0000-4000-8000-000000000002',
     'PRESENTAR', 'Presentar por Mesa de Partes virtual', 'EXPEDIENTE_CREAR', true, true, false, true, '22000000-0000-4000-8000-000000000001', 0),
    (gen_random_uuid(), '20000000-0000-4000-8000-000000000001', '21000000-0000-4000-8000-000000000001', '21000000-0000-4000-8000-000000000006',
     'DESISTIR', 'Desistir del trámite', 'EXPEDIENTE_CREAR', true, false, false, false, null, 1),
    (gen_random_uuid(), '20000000-0000-4000-8000-000000000001', '21000000-0000-4000-8000-000000000002', '21000000-0000-4000-8000-000000000003',
     'ADMITIR', 'Admitir a evaluación', 'EXPEDIENTE_DERIVAR', false, false, false, false, null, 2),
    (gen_random_uuid(), '20000000-0000-4000-8000-000000000001', '21000000-0000-4000-8000-000000000003', '21000000-0000-4000-8000-000000000004',
     'OBSERVAR', 'Observar', 'EXPEDIENTE_EVALUAR', false, false, true, false, null, 3),
    (gen_random_uuid(), '20000000-0000-4000-8000-000000000001', '21000000-0000-4000-8000-000000000003', '21000000-0000-4000-8000-000000000005',
     'ATENDER', 'Atender', 'EXPEDIENTE_EVALUAR', false, false, true, false, '22000000-0000-4000-8000-000000000002', 4),
    (gen_random_uuid(), '20000000-0000-4000-8000-000000000001', '21000000-0000-4000-8000-000000000004', '21000000-0000-4000-8000-000000000003',
     'SUBSANAR', 'Enviar subsanación', 'EXPEDIENTE_SUBSANAR', true, true, false, true, null, 5),
    (gen_random_uuid(), '20000000-0000-4000-8000-000000000001', '21000000-0000-4000-8000-000000000004', '21000000-0000-4000-8000-000000000006',
     'ARCHIVAR', 'Archivar por no subsanar', 'EXPEDIENTE_EVALUAR', false, false, true, false, null, 6);

insert into requisito_documental (id, tipo_tramite_id, codigo, nombre, descripcion, obligatorio, condicion, orden,
                                  servicio_verificacion) values
    (gen_random_uuid(), '20000000-0000-4000-8000-000000000001', 'FUT', 'Formulario Único de Trámite (FUT)',
     'Solicitud firmada que describe el pedido.', true, null, 0, null),
    (gen_random_uuid(), '20000000-0000-4000-8000-000000000001', 'DNI', 'Copia del DNI',
     'Ambas caras, legible.', true, null, 1, 'RENIEC'),
    (gen_random_uuid(), '20000000-0000-4000-8000-000000000001', 'SUSTENTO', 'Documentos de sustento',
     'Cualquier documento que respalde la solicitud.', false, null, 2, null),
    (gen_random_uuid(), '20000000-0000-4000-8000-000000000001', 'CONADIS', 'Certificado de discapacidad (CONADIS)',
     'Solo si declara condición de discapacidad.', true, '{"atributo": "discapacidad", "igual": true}', 3, null);
