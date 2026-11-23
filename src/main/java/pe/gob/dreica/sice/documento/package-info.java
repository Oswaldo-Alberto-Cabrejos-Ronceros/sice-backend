/**
 * Gestión de archivos: carga de PDF, hash SHA-256, versiones y detección de duplicados.
 * No expone endpoints propios: los módulos dueños del expediente controlan el acceso.
 */
@org.springframework.modulith.ApplicationModule(displayName = "Documentos")
package pe.gob.dreica.sice.documento;
