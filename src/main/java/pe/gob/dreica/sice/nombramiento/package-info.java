/**
 * Proceso 1: nombramiento docente (TO-BE). Se construye sobre el motor de trámites: cada postulación es un
 * expediente del tipo {@code NOMBRAMIENTO_DOCENTE} y los hitos E1–E6 son transiciones del flujo configurado en
 * {@code V100__nombramiento.sql}. Este módulo aporta lo propio del concurso: convocatoria, plazas, verificación
 * con la PIDE, alertas, méritos, reclamos, adjudicación con control de concurrencia, resolución y toma de posesión.
 */
@org.springframework.modulith.ApplicationModule(displayName = "Nombramiento docente")
package pe.gob.dreica.sice.nombramiento;
