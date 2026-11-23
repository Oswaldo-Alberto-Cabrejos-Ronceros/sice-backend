-- Paso 1 de la guía: configurar el flujo en la base de datos (estados, hitos, transiciones y requisitos).
-- Proceso de ejemplo (solo en pruebas): versión V8000 para no chocar con los rangos reservados
-- (núcleo V1–V99, nombramiento V100–V199, procesos futuros V200+ en bloques de 100, semillas V9000+).

insert into tipo_tramite (id, codigo, version, nombre, sigla, descripcion, activo, unidad_inicial_id,
                          permite_inicio_ciudadano, creado_en)
select '80000000-0000-4000-8000-000000000001', 'CONSTANCIA_TRABAJO', 1, 'Constancia de trabajo', 'CT',
       'Constancia de servicios prestados emitida por el Área de Personal.', true, u.id, true, now()
from unidad_organica u where u.codigo = 'DREI-MP';

insert into estado (id, tipo_tramite_id, codigo, nombre, es_inicial, es_final, publico, atiende_solicitante,
                    orden, plazo_cantidad, plazo_unidad, plazo_alerta_previa) values
    ('81000000-0000-4000-8000-000000000001', '80000000-0000-4000-8000-000000000001', 'SOLICITADA',  'Solicitada',  true,  false, false, true,  0, 5,    'HABILES', 1),
    ('81000000-0000-4000-8000-000000000002', '80000000-0000-4000-8000-000000000001', 'EN_ATENCION', 'En atención', false, false, true,  false, 1, 3,    'HABILES', 1),
    ('81000000-0000-4000-8000-000000000003', '80000000-0000-4000-8000-000000000001', 'EMITIDA',     'Emitida',     false, true,  true,  false, 2, null, null,      null);

insert into hito (id, tipo_tramite_id, codigo, nombre, orden) values
    ('82000000-0000-4000-8000-000000000001', '80000000-0000-4000-8000-000000000001', 'SOLICITUD', 'Solicitud presentada', 1),
    ('82000000-0000-4000-8000-000000000002', '80000000-0000-4000-8000-000000000001', 'EMISION',   'Constancia emitida',   2);

insert into transicion (id, tipo_tramite_id, origen_id, destino_id, codigo_accion, nombre, permiso_requerido,
                        solo_solicitante, requiere_checklist_completo, requiere_comentario, emite_cargo, hito_id, orden) values
    (gen_random_uuid(), '80000000-0000-4000-8000-000000000001', '81000000-0000-4000-8000-000000000001', '81000000-0000-4000-8000-000000000002',
     'PRESENTAR', 'Presentar solicitud', 'EXPEDIENTE_CREAR', true, true, false, true, '82000000-0000-4000-8000-000000000001', 0),
    (gen_random_uuid(), '80000000-0000-4000-8000-000000000001', '81000000-0000-4000-8000-000000000002', '81000000-0000-4000-8000-000000000003',
     'EMITIR', 'Emitir constancia', 'EXPEDIENTE_EVALUAR', false, false, true, false, '82000000-0000-4000-8000-000000000002', 1);

insert into requisito_documental (id, tipo_tramite_id, codigo, nombre, descripcion, obligatorio, condicion, orden,
                                  servicio_verificacion) values
    (gen_random_uuid(), '80000000-0000-4000-8000-000000000001', 'FUT', 'Formulario Único de Trámite (FUT)',
     'Solicitud firmada indicando el periodo laborado.', true, null, 0, null);
