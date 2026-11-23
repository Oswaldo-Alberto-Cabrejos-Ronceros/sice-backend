-- Registro de publicación de eventos de Spring Modulith (esquema v2): los eventos procesados de forma asíncrona
-- (p. ej. la verificación con la PIDE) quedan guardados y se reintentan si el servidor se reinicia.
CREATE TABLE IF NOT EXISTS event_publication
(
  id                     UUID NOT NULL,
  listener_id            TEXT NOT NULL,
  event_type             TEXT NOT NULL,
  serialized_event       TEXT NOT NULL,
  publication_date       TIMESTAMP WITH TIME ZONE NOT NULL,
  completion_date        TIMESTAMP WITH TIME ZONE,
  status                 TEXT,
  completion_attempts    INT,
  last_resubmission_date TIMESTAMP WITH TIME ZONE,
  PRIMARY KEY (id)
);
CREATE INDEX IF NOT EXISTS event_publication_serialized_event_hash_idx ON event_publication USING hash(serialized_event);
CREATE INDEX IF NOT EXISTS event_publication_by_completion_date_idx ON event_publication (completion_date);

-- Permiso de las transiciones que solo ejecuta el sistema (no se asigna a ningún rol).
insert into permiso (codigo, descripcion, modulo) values
    ('SISTEMA', 'Acciones automáticas del sistema (no asignable a roles)', 'tramite');
