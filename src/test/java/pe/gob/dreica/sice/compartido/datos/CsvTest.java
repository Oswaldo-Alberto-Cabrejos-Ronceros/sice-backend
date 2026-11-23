package pe.gob.dreica.sice.compartido.datos;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

class CsvTest {

    @Test
    void escapaComasComillasYSaltos() {
        assertThat(Csv.celda("a,b")).isEqualTo("\"a,b\"");
        assertThat(Csv.celda("dijo \"hola\"")).isEqualTo("\"dijo \"\"hola\"\"\"");
        assertThat(Csv.celda(null)).isEmpty();
    }

    @Test
    void neutralizaFormulasDeHojaDeCalculo() {
        assertThat(Csv.celda("=HYPERLINK(\"x\")")).startsWith("\"'=");
        assertThat(Csv.celda("+51999")).isEqualTo("'+51999");
        assertThat(Csv.celda(-5)).isEqualTo("-5");
    }

    @Test
    void incluyeBomParaQueExcelRespeteLasTildes() {
        String csv = new String(Csv.escribir(List.of("nombre"), List.of(List.of("Ñandú"))), StandardCharsets.UTF_8);
        assertThat(csv).startsWith("﻿nombre\r\nÑandú\r\n");
    }
}
