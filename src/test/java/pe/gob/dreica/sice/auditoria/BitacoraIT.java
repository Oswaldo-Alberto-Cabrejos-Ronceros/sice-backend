package pe.gob.dreica.sice.auditoria;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import pe.gob.dreica.sice.auditoria.aplicacion.VerificadorCadena;
import pe.gob.dreica.sice.soporte.ClienteApi;
import pe.gob.dreica.sice.soporte.PruebaIntegracion;

@PruebaIntegracion
class BitacoraIT {

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcClient jdbc;
    @Autowired
    VerificadorCadena verificador;
    @Autowired
    TransactionTemplate transacciones;

    @Test
    void cadaInicioDeSesionQuedaEnLaBitacoraYLaCadenaEsIntegra() throws Exception {
        String auditor = ClienteApi.bearer(mvc, ClienteApi.AUDITOR);
        mvc.perform(get("/api/auditoria/eventos").param("accion", "INICIO_SESION").header("Authorization", auditor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].hash").isNotEmpty());
        mvc.perform(post("/api/auditoria/verificacion").header("Authorization", auditor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.integra").value(true));
    }

    @Test
    void laBaseDeDatosRechazaModificarOBorrarEventos() throws Exception {
        ClienteApi.token(mvc, ClienteApi.ADMIN);
        assertThatThrownBy(() -> jdbc.sql("update evento_auditoria set datos = '{}' where secuencia = 1").update())
                .rootCause().hasMessageContaining("solo inserci");
        assertThatThrownBy(() -> jdbc.sql("delete from evento_auditoria where secuencia = 1").update())
                .rootCause().hasMessageContaining("solo inserci");
    }

    @Test
    void laVerificacionDetectaUnEslabonAlterado() throws Exception {
        ClienteApi.token(mvc, ClienteApi.ADMIN);
        ClienteApi.token(mvc, ClienteApi.COMITE);
        long objetivo = jdbc.sql("select max(secuencia) - 1 from evento_auditoria").query(Long.class).single();

        // Simula a un DBA que desactiva el trigger y altera un registro. Se revierte al terminar.
        var resultado = transacciones.execute(estado -> {
            jdbc.sql("alter table evento_auditoria disable trigger tr_bitacora_sin_update_delete").update();
            jdbc.sql("update evento_auditoria set datos = '{\"alterado\":true}' where secuencia = ?").param(objetivo).update();
            var r = verificador.recorrer();
            estado.setRollbackOnly();
            return r;
        });

        assertThat(resultado.integra()).isFalse();
        assertThat(resultado.primerEslabonRoto()).isEqualTo(objetivo);
        assertThat(resultado.motivo()).contains("alterado");
        assertThat(verificador.recorrer().integra()).isTrue();
    }

    @Test
    void soloElAuditorPuedeVerificar() throws Exception {
        mvc.perform(post("/api/auditoria/verificacion").header("Authorization", ClienteApi.bearer(mvc, ClienteApi.MESA_PARTES)))
                .andExpect(status().isForbidden());
    }
}
