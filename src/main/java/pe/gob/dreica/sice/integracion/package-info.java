/**
 * Integración con servicios externos: PIDE (RENIEC, SUNEDU/MINEDU, PNP/PJ, MINSA), firma electrónica y digital,
 * SMS, cálculo de tiempo de traslado y sistema de escalafón.
 * <p>
 * Cada servicio es un puerto (interfaz pública de este paquete). Hoy solo existen adaptadores simulados en
 * {@code integracion.simulado}; cuando haya convenios se agrega un adaptador real y se activa por propiedad,
 * sin cambiar a los módulos que los usan.
 */
@org.springframework.modulith.ApplicationModule(displayName = "Integración (PIDE y servicios externos)")
package pe.gob.dreica.sice.integracion;
