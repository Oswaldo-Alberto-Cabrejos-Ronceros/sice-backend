package pe.gob.dreica.sice.nombramiento.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import pe.gob.dreica.sice.compartido.error.ConflictoException;
import pe.gob.dreica.sice.integracion.Coordenada;
import pe.gob.dreica.sice.integracion.ServicioAntecedentes.ResultadoAntecedentes;
import pe.gob.dreica.sice.integracion.ServicioGradosTitulos.Grado;
import pe.gob.dreica.sice.integracion.ServicioGradosTitulos.TipoGrado;
import pe.gob.dreica.sice.integracion.ServicioSalud.CertificadoSalud;
import pe.gob.dreica.sice.nombramiento.dominio.VerificacionDocumento.Semaforo;
import pe.gob.dreica.sice.organizacion.UnidadPlazo;

class ReglasNombramientoTest {

    private static final UUID UGEL = UUID.randomUUID();
    private static final Instant AHORA = Instant.parse("2026-10-18T15:00:00Z");

    static Postulacion postulacion(String dni, Set<String> tipos) {
        return new Postulacion(UUID.randomUUID(), UUID.randomUUID(),
                new Postulacion.DatosPersonales(dni, "ROSA", "QUISPE HUAMAN", LocalDate.of(1990, 1, 1), "ICA",
                        new Coordenada(-14.06, -75.72)),
                new Postulacion.DatosPostulacion("912345678", "a@b.pe", "IESPP Ica", 2015, "EDUCACION PRIMARIA",
                        "PRIMARIA", "EBR", UGEL, tipos, false, false), AHORA);
    }

    static Plaza plaza(Set<String> tipos, UUID ugel) {
        var ie = new InstitucionEducativa("0300001", "IE", ugel, "ICA", -14.06, -75.72, false);
        return new Plaza(UUID.randomUUID(), "P1", ie, "PRIMARIA", "EBR", "EDUCACION PRIMARIA", tipos, null);
    }

    @Test
    void lasPlazasEspecialesExigenHaberPostuladoAEseTipo() {
        assertThat(ReglasElegibilidad.cumpleRequisitos(postulacion("40000011", Set.of()), plaza(Set.of(), UGEL))).isTrue();
        assertThat(ReglasElegibilidad.cumpleRequisitos(postulacion("40000011", Set.of()), plaza(Set.of("EIB"), UGEL))).isFalse();
        assertThat(ReglasElegibilidad.cumpleRequisitos(postulacion("40000011", Set.of("EIB")), plaza(Set.of("EIB"), UGEL))).isTrue();
        assertThat(ReglasElegibilidad.cumpleRequisitos(postulacion("40000011", Set.of()), plaza(Set.of(), UUID.randomUUID()))).isFalse();
        assertThat(ReglasElegibilidad.dentroDelRango(30, 0, 45)).isTrue();
        assertThat(ReglasElegibilidad.dentroDelRango(46, 0, 45)).isFalse();
    }

    @Test
    void semaforoDeTitulosAntecedentesYSalud() {
        var p = postulacion("40000011", Set.of());
        var tituloOk = new Grado(TipoGrado.TITULO_PROFESIONAL, "PROFESOR", "EDUCACION PRIMARIA", "IESPP", LocalDate.now(), "MINEDU");
        var tituloOtro = new Grado(TipoGrado.TITULO_PROFESIONAL, "PROFESOR", "MATEMATICA", "IESPP", LocalDate.now(), "MINEDU");
        assertThat(ReglasVerificacion.titulo(p, List.of(tituloOk)).semaforo()).isEqualTo(Semaforo.VERDE);
        assertThat(ReglasVerificacion.titulo(p, List.of(tituloOtro)).semaforo()).isEqualTo(Semaforo.AMARILLO);
        assertThat(ReglasVerificacion.titulo(p, List.of()).semaforo()).isEqualTo(Semaforo.ROJO);
        assertThat(ReglasVerificacion.antecedentes(new ResultadoAntecedentes(true, false, false, AHORA)).semaforo()).isEqualTo(Semaforo.ROJO);
        LocalDate hoy = LocalDate.of(2026, 10, 18);
        var vencido = new CertificadoSalud("C1", "HRI", hoy.minusMonths(14), hoy.minusMonths(2), true);
        assertThat(ReglasVerificacion.salud(Optional.of(vencido), hoy).semaforo()).isEqualTo(Semaforo.AMARILLO);
    }

    @Test
    void elMotorDeAlertasPriorizaPeroNoDecide() {
        var p = postulacion("40000011", Set.of());
        var rojo = new VerificacionDocumento(p.getId(), "TITULO", UUID.randomUUID(), "SUNEDU", Semaforo.ROJO, "no existe", AHORA);
        var vinculo = new VinculoDeclarado(UUID.randomUUID(), null, "quispe huaman", "Hermano", AHORA);
        var alertas = MotorAlertas.evaluar(new MotorAlertas.Entrada(p, List.of(rojo),
                Map.of("DNI", List.of(UUID.randomUUID())), 1, List.of(vinculo)));
        assertThat(alertas).extracting(MotorAlertas.Propuesta::tipo).containsExactlyInAnyOrder(
                Alerta.Tipo.DOCUMENTO_DUPLICADO, Alerta.Tipo.TITULO_NO_REGISTRADO, Alerta.Tipo.POSTULACION_SOSPECHOSA,
                Alerta.Tipo.CONFLICTO_INTERES);
    }

    @Test
    void laConvocatoriaSoloAvanzaDeFase() {
        var parametros = new Convocatoria.Parametros(new BigDecimal("60"), new BigDecimal("0.7"), new BigDecimal("0.3"),
                new BigDecimal("15"), new BigDecimal("10"), List.of("Sede 1"), AHORA, 1, UnidadPlazo.HABILES, 10, 120, 2,
                0, 45, null);
        var c = new Convocatoria("NOM-X", "X", 2026, parametros, AHORA);
        assertThatThrownBy(() -> c.avanzarA(Convocatoria.Fase.EVALUACION)).isInstanceOf(ConflictoException.class);
        c.avanzarA(Convocatoria.Fase.EXAMEN);
        assertThat(c.getFase()).isEqualTo(Convocatoria.Fase.EXAMEN);
        assertThat(c.sedes()).containsExactly("Sede 1");
    }

    @Test
    void unaPlazaNoSePuedeReservarDosVeces() {
        var plaza = plaza(Set.of(), UGEL);
        plaza.reservar();
        assertThatThrownBy(plaza::reservar).isInstanceOf(ConflictoException.class).hasMessageContaining("tomada");
        plaza.liberar();
        plaza.reservar();
        plaza.adjudicar();
        assertThat(plaza.getEstado()).isEqualTo(Plaza.Estado.ADJUDICADA);
    }
}
