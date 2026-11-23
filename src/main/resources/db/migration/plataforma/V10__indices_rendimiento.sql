-- Sprint 4 (P-20): índices para las consultas más frecuentes medidas en la prueba de carga.

-- Contador de avisos no leídos: lo consulta cada usuario con sesión una vez por minuto.
create index ix_notificacion_no_leidas on notificacion (destinatario_id)
    where canal = 'CASILLA' and leida_en is null;

-- Filtros de la bitácora por actor y por rango de fechas (anclas diarias de datos abiertos).
create index ix_evento_actor_fecha on evento_auditoria (actor_id, sello_tiempo) where actor_id is not null;
create index ix_evento_fecha on evento_auditoria (sello_tiempo);

-- Línea de tiempo pública por código de expediente.
create index ix_movimiento_fecha on movimiento (ocurrido_en);
