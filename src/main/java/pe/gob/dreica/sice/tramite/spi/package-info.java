/**
 * Puntos de extensión del motor. Un proceso nuevo implementa estas interfaces como beans de Spring
 * en su propio módulo; el motor las descubre por {@code codigoTipoTramite()} y {@code codigoAccion()}.
 * Ver docs/como-agregar-un-proceso.md.
 */
@org.springframework.modulith.NamedInterface("spi")
package pe.gob.dreica.sice.tramite.spi;
