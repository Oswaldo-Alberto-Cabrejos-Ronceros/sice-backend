/**
 * Tablero de indicadores de la tesis (tiempos, trazabilidad y transparencia) con comparación entre la línea base
 * del proceso manual (AS-IS) y el sistema (TO-BE), y exportación de la ficha de registro a CSV y Excel.
 * Lee las vistas que publica el motor de trámites; los procesos aportan indicadores propios con
 * {@link pe.gob.dreica.sice.indicadores.ProveedorIndicadores}.
 */
@org.springframework.modulith.ApplicationModule(displayName = "Indicadores (KPI)")
package pe.gob.dreica.sice.indicadores;
