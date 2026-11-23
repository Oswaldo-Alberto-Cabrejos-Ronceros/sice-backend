-- Bitácora de auditoría append-only con hash encadenado.
-- La inmutabilidad se garantiza en dos capas: este trigger y la falta de privilegios UPDATE/DELETE
-- del usuario de la aplicación (ver infra/postgres/init).

create table evento_auditoria (
    secuencia     bigint primary key,
    sello_tiempo  timestamptz  not null,
    actor_id      uuid,
    actor_roles   varchar(200),
    ip            varchar(45),
    accion        varchar(60)  not null,
    tipo_recurso  varchar(40)  not null,
    recurso_id    varchar(80),
    expediente_id uuid,
    hito          varchar(20),
    datos         text         not null,
    hash_previo   varchar(64)  not null,
    hash          varchar(64)  not null unique,
    constraint ck_evento_secuencia check (secuencia > 0)
);
create index ix_evento_expediente on evento_auditoria (expediente_id) where expediente_id is not null;
create index ix_evento_accion_fecha on evento_auditoria (accion, sello_tiempo);

create function bitacora_inmutable() returns trigger
    language plpgsql as
$$
begin
    raise exception 'La bitácora de auditoría es de solo inserción (operación % rechazada)', tg_op
        using errcode = 'insufficient_privilege';
end;
$$;

create trigger tr_bitacora_sin_update_delete
    before update or delete on evento_auditoria
    for each row execute function bitacora_inmutable();

create trigger tr_bitacora_sin_truncate
    before truncate on evento_auditoria
    for each statement execute function bitacora_inmutable();

do
$$
begin
    if exists (select 1 from pg_roles where rolname = 'sice_app') then
        revoke update, delete, truncate on evento_auditoria from sice_app;
        revoke update, delete, truncate on version_documento from sice_app;
        revoke update, delete, truncate on movimiento from sice_app;
        revoke update, delete, truncate on cargo_electronico from sice_app;
    end if;
end;
$$;
