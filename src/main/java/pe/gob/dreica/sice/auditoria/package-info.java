/**
 * Bitácora de auditoría inmutable: tabla append-only con hash encadenado y sello de tiempo.
 * Escucha todo {@link pe.gob.dreica.sice.compartido.evento.EventoAuditable} publicado por los demás módulos.
 */
@org.springframework.modulith.ApplicationModule(displayName = "Auditoría")
package pe.gob.dreica.sice.auditoria;
