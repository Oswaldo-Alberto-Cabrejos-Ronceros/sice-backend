/**
 * Notificaciones: casilla electrónica (con acuse de lectura), correo y SMS (simulado). Escucha los eventos del
 * motor de trámites después de confirmarse cada transacción y usa plantillas configurables por proceso y acción.
 * Otros módulos pueden pedir un aviso directo publicando {@link pe.gob.dreica.sice.notificacion.NotificacionSolicitada}.
 */
@org.springframework.modulith.ApplicationModule(displayName = "Notificaciones")
package pe.gob.dreica.sice.notificacion;
