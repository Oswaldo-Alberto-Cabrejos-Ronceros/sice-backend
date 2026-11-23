package pe.gob.dreica.sice.compartido.datos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.dhatim.fastexcel.Workbook;
import org.junit.jupiter.api.Test;
import pe.gob.dreica.sice.compartido.error.ReglaNegocioException;

class LectorTablaTest {

    @Test
    void leeLaPrimeraHojaDeUnExcelConNumerosTextosYFilasVacias() throws IOException {
        var salida = new ByteArrayOutputStream();
        var libro = new Workbook(salida, "prueba", "1.0");
        var hoja = libro.newWorksheet("Plazas");
        hoja.value(0, 0, "Código de plaza");
        hoja.value(0, 1, "Código modular");
        hoja.value(1, 0, 2701001);
        hoja.value(1, 1, "0300001");
        // Fila 3 vacía: se omite, pero la siguiente conserva su número real (4).
        hoja.value(3, 0, "A-1");
        hoja.value(3, 2, "Ñandú «EIB»");
        libro.newWorksheet("Otra").value(0, 0, "no se lee");
        libro.finish();

        var tabla = LectorTabla.leer(salida.toByteArray());

        assertThat(tabla.cabecera()).containsExactly("Código de plaza", "Código modular");
        assertThat(tabla.filas()).hasSize(2);
        assertThat(tabla.filas().get(0).numero()).isEqualTo(2);
        assertThat(tabla.filas().get(0).celdas()).containsExactly("2701001", "0300001");
        assertThat(tabla.filas().get(1).numero()).isEqualTo(4);
        assertThat(tabla.filas().get(1).celda(0)).isEqualTo("A-1");
        assertThat(tabla.filas().get(1).celda(2)).isEqualTo("Ñandú «EIB»");
        assertThat(tabla.filas().get(1).celda(9)).isEmpty();
    }

    @Test
    void leeCsvConPuntoYComaComillasYBom() {
        String csv = "﻿codigo;nombre\r\n1;\"Colegio \"\"San José\"\"; Ica\"\r\n\r\n2;Otro\r\n";
        var tabla = LectorTabla.leer(csv.getBytes(StandardCharsets.UTF_8));
        assertThat(tabla.cabecera()).containsExactly("codigo", "nombre");
        assertThat(tabla.filas()).extracting(LectorTabla.Fila::numero).containsExactly(2, 4);
        assertThat(tabla.filas().get(0).celdas()).containsExactly("1", "Colegio \"San José\"; Ica");
    }

    @Test
    void quitaCaracteresDeControlYAcotaElLargo() {
        String csv = "a\n" + "x\u0007y" + "\n" + "z".repeat(5000) + "\n";
        var filas = LectorTabla.leer(csv.getBytes(StandardCharsets.UTF_8)).filas();
        assertThat(filas.get(0).celda(0)).isEqualTo("x y");
        assertThat(filas.get(1).celda(0)).hasSize(500);
    }

    @Test
    void rechazaExcelAntiguoArchivoVacioYZipQueNoEsExcel() throws IOException {
        assertThatThrownBy(() -> LectorTabla.leer(new byte[] {(byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0, 0}))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining(".xlsx");
        assertThatThrownBy(() -> LectorTabla.leer(new byte[0])).isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> LectorTabla.leer(zip(List.of("hola.txt"), "hola".getBytes())))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("No se pudo leer el Excel");
    }

    @Test
    void noResuelveEntidadesExternas() throws IOException {
        String xxe = """
                <?xml version="1.0"?><!DOCTYPE x [<!ENTITY e SYSTEM "file:///etc/passwd">]>
                <worksheet><sheetData><row r="1"><c r="A1" t="inlineStr"><is><t>&e;</t></is></c></row></sheetData></worksheet>""";
        byte[] libro = zip(List.of("xl/workbook.xml", "xl/worksheets/sheet1.xml"),
                "<workbook><sheets><sheet/></sheets></workbook>".getBytes(), xxe.getBytes());
        // O se rechaza el archivo, o la entidad queda sin resolver: nunca aparece el contenido del archivo del servidor.
        try {
            var tabla = LectorTabla.leer(libro);
            assertThat(tabla.cabecera()).noneMatch(c -> c.contains("root"));
        } catch (ReglaNegocioException esperado) {
            assertThat(esperado.getMessage()).doesNotContain("root");
        }
    }

    @Test
    void detieneUnaBombaZip() throws IOException {
        byte[] ceros = new byte[40 * 1024 * 1024];
        byte[] libro = zip(List.of("xl/workbook.xml", "xl/worksheets/sheet1.xml"),
                "<workbook/>".getBytes(), ceros);
        assertThat(libro.length).isLessThan(200_000);
        assertThatThrownBy(() -> LectorTabla.leer(libro)).isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("demasiado grande");
    }

    @Test
    void limitaElNumeroDeFilas() {
        var csv = new StringBuilder("a\n");
        for (int i = 0; i <= LectorTabla.MAX_FILAS; i++) {
            csv.append(i).append('\n');
        }
        assertThatThrownBy(() -> LectorTabla.leer(csv.toString().getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("filas");
    }

    private static byte[] zip(List<String> nombres, byte[]... contenidos) throws IOException {
        var salida = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(salida)) {
            for (int i = 0; i < nombres.size(); i++) {
                zip.putNextEntry(new ZipEntry(nombres.get(i)));
                zip.write(contenidos[i]);
                zip.closeEntry();
            }
        }
        return salida.toByteArray();
    }
}
