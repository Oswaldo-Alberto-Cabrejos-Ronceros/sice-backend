package pe.gob.dreica.sice.nombramiento.aplicacion;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import jakarta.validation.constraints.Size;
import org.dhatim.fastexcel.Workbook;
import org.dhatim.fastexcel.Worksheet;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.gob.dreica.sice.compartido.datos.LectorTabla;
import pe.gob.dreica.sice.compartido.error.ReglaNegocioException;
import pe.gob.dreica.sice.compartido.hash.Hashes;
import pe.gob.dreica.sice.nombramiento.dominio.Convocatoria;
import pe.gob.dreica.sice.nombramiento.dominio.InstitucionEducativa;
import pe.gob.dreica.sice.nombramiento.dominio.Plaza;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioInstituciones;
import pe.gob.dreica.sice.nombramiento.dominio.RepositorioPlazas;
import pe.gob.dreica.sice.organizacion.DirectorioUnidades;

/**
 * Carga de plazas de una convocatoria, pensada para que el Comité no dependa de un CSV perfecto: las filas se leen
 * de un Excel (o se escriben en pantalla), se revisan campo por campo y se corrigen antes de guardar. Nada se guarda
 * mientras quede un error (todo o nada) y el servidor vuelve a revisar todo al guardar.
 */
@Service
public class CargaPlazas {

    public static final List<String> NIVELES = List.of("INICIAL", "PRIMARIA", "SECUNDARIA");
    public static final List<String> MODALIDADES = List.of("EBR", "EBA", "EBE");
    public static final List<String> TIPOS = List.of("EIB", "RELIGIOSA", "FRONTERA");
    static final List<String> ESPECIALIDADES = List.of("EDUCACION INICIAL", "EDUCACION PRIMARIA", "MATEMATICA",
            "COMUNICACION", "CIENCIA Y TECNOLOGIA", "CIENCIAS SOCIALES", "DESARROLLO PERSONAL CIUDADANIA Y CIVICA",
            "INGLES", "EDUCACION FISICA", "ARTE Y CULTURA", "EDUCACION RELIGIOSA", "EDUCACION PARA EL TRABAJO");

    private static final String CODIGO_PLAZA = "[A-Z0-9-]{1,20}";
    private static final String SOLO_LETRAS = "[A-ZÑ][A-ZÑ ]*";

    private final RepositorioPlazas plazas;
    private final RepositorioInstituciones instituciones;
    private final DirectorioUnidades unidades;
    private final Soporte soporte;

    public CargaPlazas(RepositorioPlazas plazas, RepositorioInstituciones instituciones, DirectorioUnidades unidades,
            Soporte soporte) {
        this.plazas = plazas;
        this.instituciones = instituciones;
        this.unidades = unidades;
        this.soporte = soporte;
    }

    /** Una fila tal como la escribe el usuario (todo texto; la revisión la normaliza). Los límites evitan cuerpos enormes. */
    public record FilaPlaza(Integer fila, @Size(max = 200) String codigoPlaza, @Size(max = 200) String codigoModular,
            @Size(max = 200) String nivel, @Size(max = 200) String modalidad, @Size(max = 200) String especialidad,
            @Size(max = 5) List<@Size(max = 200) String> tipos, @Size(max = 200) String lengua) {
    }

    /** Fila normalizada, con el nombre de la institución (si existe) y los errores por campo. */
    public record FilaRevisada(Integer fila, String codigoPlaza, String codigoModular, String institucion,
            String nivel, String modalidad, String especialidad, List<String> tipos, String lengua,
            Map<String, String> errores) {
    }

    public record Revision(List<FilaRevisada> filas, int conErrores, int guardadas) {
    }

    public record InstitucionOpcion(String codigoModular, String nombre, String distrito) {
    }

    public record Catalogo(List<String> niveles, List<String> modalidades, List<String> tipos,
            List<String> especialidades) {
    }

    // ------------------------------------------------------------------ consultas

    @Transactional(readOnly = true)
    public Catalogo catalogo(UUID convocatoriaId) {
        Set<String> especialidades = new TreeSet<>(ESPECIALIDADES);
        plazas.findByConvocatoriaIdOrderByCodigoPlaza(convocatoriaId).forEach(p -> especialidades.add(p.getEspecialidad()));
        return new Catalogo(NIVELES, MODALIDADES, TIPOS, List.copyOf(especialidades));
    }

    @Transactional(readOnly = true)
    public List<InstitucionOpcion> buscarInstituciones(String texto) {
        // Sin comodines de LIKE: el texto se busca literal.
        String t = texto == null ? "" : texto.replaceAll("[%_\\\\]", "").strip();
        if (t.length() > 60) {
            t = t.substring(0, 60);
        }
        return instituciones.buscar(t, org.springframework.data.domain.PageRequest.of(0, 20)).stream()
                .map(i -> new InstitucionOpcion(i.getCodigoModular(), i.getNombre(), i.getDistrito())).toList();
    }

    // ------------------------------------------------------------------ lectura, revisión y guardado

    /** Lee un Excel o CSV y lo devuelve revisado; no guarda nada. */
    @Transactional(readOnly = true)
    public Revision leer(UUID convocatoriaId, byte[] archivo) {
        soporte.convocatoria(convocatoriaId);
        return revisarFilas(convocatoriaId, deTabla(LectorTabla.leer(archivo)));
    }

    @Transactional(readOnly = true)
    public Revision revisar(UUID convocatoriaId, List<FilaPlaza> filas) {
        soporte.convocatoria(convocatoriaId);
        return revisarFilas(convocatoriaId, filas);
    }

    /** Guarda todas las filas o ninguna. Si hay errores, devuelve la revisión con {@code guardadas = 0}. */
    @Transactional
    public Revision guardar(UUID convocatoriaId, List<FilaPlaza> filas, String origen) {
        Convocatoria c = soporte.convocatoria(convocatoriaId);
        c.exigirFase(Convocatoria.Fase.INSCRIPCION);
        if (filas.isEmpty()) {
            throw new ReglaNegocioException("sin-plazas", "Agregue al menos una plaza.");
        }
        Revision r = revisarFilas(convocatoriaId, filas);
        if (r.conErrores() > 0) {
            return r;
        }
        Map<String, InstitucionEducativa> ies = institucionesPorCodigo(r.filas().stream().map(FilaRevisada::codigoModular).toList());
        List<Plaza> nuevas = r.filas().stream()
                .map(f -> new Plaza(convocatoriaId, f.codigoPlaza(), ies.get(f.codigoModular()), f.nivel(), f.modalidad(),
                        f.especialidad(), new LinkedHashSet<>(f.tipos()), f.lengua()))
                .toList();
        plazas.saveAll(nuevas);
        String codigos = r.filas().stream().map(FilaRevisada::codigoPlaza).collect(Collectors.joining(","));
        soporte.auditar("PLAZAS_IMPORTADAS", "CONVOCATORIA", c.getCodigo(), null,
                Map.of("plazas", nuevas.size(), "origen", origen, "sha256", Hashes.sha256(codigos.getBytes(java.nio.charset.StandardCharsets.UTF_8))));
        return new Revision(r.filas(), 0, nuevas.size());
    }

    private Revision revisarFilas(UUID convocatoriaId, List<FilaPlaza> filas) {
        if (filas.size() > LectorTabla.MAX_FILAS) {
            throw new ReglaNegocioException("demasiadas-filas",
                    "Se pueden cargar hasta " + LectorTabla.MAX_FILAS + " plazas a la vez.");
        }
        Set<String> existentes = plazas.findByConvocatoriaIdOrderByCodigoPlaza(convocatoriaId).stream()
                .map(Plaza::getCodigoPlaza).collect(Collectors.toSet());
        Map<String, InstitucionEducativa> ies = institucionesPorCodigo(
                filas.stream().map(f -> codigoModular(f.codigoModular())).toList());
        Map<String, Integer> vistos = new HashMap<>();
        List<FilaRevisada> revisadas = new ArrayList<>();
        int conErrores = 0;
        for (int i = 0; i < filas.size(); i++) {
            FilaPlaza f = filas.get(i);
            int numero = f.fila() != null ? f.fila() : i + 1;
            Map<String, String> errores = new LinkedHashMap<>();

            String codigo = mayusculas(f.codigoPlaza()).replace(" ", "");
            if (codigo.isEmpty()) {
                errores.put("codigoPlaza", "Falta el código de plaza.");
            } else if (!codigo.matches(CODIGO_PLAZA)) {
                errores.put("codigoPlaza", "Use solo números, letras o guion (máximo 20).");
            } else if (existentes.contains(codigo)) {
                errores.put("codigoPlaza", "Esta plaza ya está registrada en la convocatoria.");
            } else if (vistos.containsKey(codigo)) {
                errores.put("codigoPlaza", "Está repetida (también en la fila " + vistos.get(codigo) + ").");
            } else {
                vistos.put(codigo, numero);
            }

            String modular = codigoModular(f.codigoModular());
            InstitucionEducativa ie = ies.get(modular);
            if (modular.isEmpty()) {
                errores.put("codigoModular", "Falta el código modular de la institución.");
            } else if (ie == null) {
                errores.put("codigoModular", "No hay una institución con el código modular " + recortar(modular)
                        + ". Revise la hoja «Instituciones» de la plantilla.");
            }

            String nivel = mayusculas(f.nivel());
            if (!NIVELES.contains(nivel)) {
                errores.put("nivel", nivel.isEmpty() ? "Elija el nivel." : "Elija Inicial, Primaria o Secundaria.");
            }

            String modalidad = mayusculas(f.modalidad());
            if (modalidad.isEmpty()) {
                modalidad = "EBR";
            } else if (!MODALIDADES.contains(modalidad)) {
                errores.put("modalidad", "Elija EBR, EBA o EBE.");
            }

            String especialidad = mayusculas(f.especialidad()).replaceAll("\\s+", " ");
            if (especialidad.isEmpty()) {
                errores.put("especialidad", "Falta la especialidad.");
            } else if (especialidad.length() > 80 || !especialidad.matches(SOLO_LETRAS)) {
                errores.put("especialidad", "Use solo letras y espacios (máximo 80).");
            }

            List<String> tipos = new ArrayList<>();
            for (String t : f.tipos() == null ? List.<String>of() : f.tipos()) {
                for (String parte : mayusculas(t).split("[|,;/ ]+")) {
                    if (!parte.isEmpty() && !tipos.contains(parte)) {
                        tipos.add(parte);
                    }
                }
            }
            if (!TIPOS.containsAll(tipos)) {
                errores.put("tipos", "Los tipos válidos son EIB, Religiosa y Frontera (o vacío si es regular).");
            }

            String lengua = mayusculas(f.lengua()).replaceAll("\\s+", " ");
            if (tipos.contains("EIB") && lengua.isEmpty()) {
                errores.put("lengua", "Las plazas EIB necesitan la lengua originaria (por ejemplo QUECHUA).");
            } else if (!lengua.isEmpty() && !tipos.contains("EIB")) {
                errores.put("lengua", "La lengua solo se indica en plazas EIB.");
            } else if (!lengua.isEmpty() && (lengua.length() > 40 || !lengua.matches(SOLO_LETRAS))) {
                errores.put("lengua", "Use solo letras (máximo 40).");
            }

            if (!errores.isEmpty()) {
                conErrores++;
            }
            revisadas.add(new FilaRevisada(numero, recortar(codigo), recortar(modular), ie == null ? null : ie.getNombre(),
                    recortar(nivel), recortar(modalidad), recortar(especialidad), tipos.stream().map(CargaPlazas::recortar).toList(),
                    lengua.isEmpty() ? null : recortar(lengua), errores));
        }
        return new Revision(revisadas, conErrores, 0);
    }

    /** Ubica las columnas por su título (en cualquier orden); si no hay títulos reconocibles, usa el orden clásico. */
    private static List<FilaPlaza> deTabla(LectorTabla.Tabla tabla) {
        int[] col = {-1, -1, -1, -1, -1, -1, -1};
        List<String> cab = tabla.cabecera();
        for (int i = 0; i < cab.size(); i++) {
            String t = sinTildes(cab.get(i)).toLowerCase(Locale.ROOT);
            int campo = t.contains("tipo") ? 5 : t.contains("modular") ? 1 : t.contains("plaza") ? 0
                    : t.contains("nivel") ? 2 : t.contains("modalidad") ? 3 : t.contains("especialidad") ? 4
                    : t.contains("lengua") ? 6 : -1;
            if (campo >= 0 && col[campo] < 0) {
                col[campo] = i;
            }
        }
        if (col[0] < 0 || col[1] < 0) {
            throw new ReglaNegocioException("columnas-desconocidas",
                    "No se encontraron las columnas «Código de plaza» y «Código modular». Use la plantilla de Excel.");
        }
        return tabla.filas().stream().map(f -> new FilaPlaza(f.numero(), f.celda(col[0]), f.celda(col[1]),
                f.celda(col[2]), f.celda(col[3]), f.celda(col[4]),
                f.celda(col[5]).isBlank() ? List.of() : List.of(f.celda(col[5])), f.celda(col[6]))).toList();
    }

    private Map<String, InstitucionEducativa> institucionesPorCodigo(Collection<String> codigos) {
        Set<String> validos = codigos.stream().filter(c -> c.matches("\\d{1,10}")).collect(Collectors.toSet());
        return validos.isEmpty() ? Map.of() : instituciones.findByCodigoModularIn(validos).stream()
                .collect(Collectors.toMap(InstitucionEducativa::getCodigoModular, Function.identity()));
    }

    /** Excel convierte 0300001 en el número 300001: se devuelven los ceros a la izquierda (7 dígitos). */
    static String codigoModular(String valor) {
        String v = valor == null ? "" : valor.strip().replace(" ", "");
        return v.matches("\\d{1,6}") ? "0".repeat(7 - v.length()) + v : v;
    }

    /** Mayúsculas sin tildes (la Ñ se conserva), como se escriben en los documentos oficiales. */
    static String mayusculas(String valor) {
        return valor == null ? "" : sinTildes(valor.strip()).toUpperCase(Locale.ROOT);
    }

    private static String sinTildes(String texto) {
        String t = texto.replace('ñ', '\u0001').replace('Ñ', '\u0002');
        t = Normalizer.normalize(t, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return t.replace('\u0001', 'ñ').replace('\u0002', 'Ñ');
    }

    /** En las respuestas nunca se devuelve un valor desmesurado (aunque no pase la validación). */
    private static String recortar(String valor) {
        return valor.length() > 120 ? valor.substring(0, 120) + "…" : valor;
    }

    // ------------------------------------------------------------------ plantilla

    /** Plantilla .xlsx: hoja «Plazas» con listas desplegables, hoja «Instituciones» de consulta e instrucciones. */
    @Transactional(readOnly = true)
    public byte[] plantilla(UUID convocatoriaId) {
        Convocatoria c = soporte.convocatoria(convocatoriaId);
        List<InstitucionEducativa> ies = instituciones.findAll(org.springframework.data.domain.Sort.by("codigoModular"));
        Catalogo catalogo = catalogo(convocatoriaId);
        int ultimaFila = LectorTabla.MAX_FILAS;
        try (var salida = new ByteArrayOutputStream()) {
            Workbook libro = new Workbook(salida, "SICE-DREI", "1.0");

            Worksheet hoja = libro.newWorksheet("Plazas");
            String[] titulos = {"Código de plaza", "Código modular", "Nivel", "Modalidad", "Especialidad",
                    "Tipo de plaza", "Lengua (solo EIB)"};
            double[] anchos = {18, 18, 14, 13, 34, 16, 20};
            for (int i = 0; i < titulos.length; i++) {
                hoja.value(0, i, titulos[i]);
                hoja.style(0, i).bold().fontColor("FFFFFF").fillColor("0066CC").set();
                hoja.width(i, anchos[i]);
            }
            // Texto en los códigos: así Excel no borra los ceros a la izquierda (0300001).
            hoja.range(1, 0, ultimaFila, 1).style().format("@").set();
            hoja.freezePane(0, 1);

            Worksheet listas = libro.newWorksheet("Listas");
            escribirLista(listas, 0, "Nivel", catalogo.niveles());
            escribirLista(listas, 1, "Modalidad", catalogo.modalidades());
            escribirLista(listas, 2, "Tipo de plaza", catalogo.tipos());
            escribirLista(listas, 3, "Especialidad", catalogo.especialidades());

            Worksheet hojaIes = libro.newWorksheet("Instituciones");
            String[] titulosIe = {"Código modular", "Institución", "Distrito", "UGEL"};
            for (int i = 0; i < titulosIe.length; i++) {
                hojaIes.value(0, i, titulosIe[i]);
                hojaIes.style(0, i).bold().fillColor("E8EEF4").set();
            }
            hojaIes.width(0, 16);
            hojaIes.width(1, 48);
            hojaIes.width(2, 20);
            hojaIes.width(3, 24);
            Map<UUID, String> ugeles = new HashMap<>();
            for (int r = 0; r < ies.size(); r++) {
                InstitucionEducativa ie = ies.get(r);
                hojaIes.value(r + 1, 0, ie.getCodigoModular());
                hojaIes.value(r + 1, 1, ie.getNombre());
                hojaIes.value(r + 1, 2, ie.getDistrito());
                hojaIes.value(r + 1, 3, ugeles.computeIfAbsent(ie.getUgelId(),
                        id -> unidades.porId(id).map(DirectorioUnidades.UnidadResumen::nombre).orElse("")));
            }
            hojaIes.freezePane(0, 1);

            // Listas desplegables (el usuario elige en lugar de escribir; si escribe otra cosa, Excel avisa).
            lista(hoja, 1, ultimaFila, 1, "Instituciones!$A$2:$A$" + Math.max(2, ies.size() + 1),
                    "Elija un código de la hoja «Instituciones».");
            lista(hoja, 1, ultimaFila, 2, "Listas!$A$2:$A$" + (catalogo.niveles().size() + 1), "Elija un nivel de la lista.");
            lista(hoja, 1, ultimaFila, 3, "Listas!$B$2:$B$" + (catalogo.modalidades().size() + 1), "Elija una modalidad de la lista.");
            lista(hoja, 1, ultimaFila, 5, "Listas!$C$2:$C$" + (catalogo.tipos().size() + 1),
                    "Elija EIB, RELIGIOSA o FRONTERA, o déjelo vacío si es una plaza regular.");
            hoja.range(1, 4, ultimaFila, 4).validateWithListByFormula(
                    "Listas!$D$2:$D$" + (catalogo.especialidades().size() + 1)).allowBlank(true)
                    .errorStyle(org.dhatim.fastexcel.DataValidationErrorStyle.INFORMATION)
                    .showErrorMessage(true).errorTitle("Especialidad").error("No está en la lista; se aceptará si es correcta.");

            Worksheet ayuda = libro.newWorksheet("Instrucciones");
            String[] lineas = {
                    "Plazas para la convocatoria " + c.getCodigo() + " · " + c.getNombre(),
                    "",
                    "1. Escriba una plaza por fila en la hoja «Plazas». No cambie los títulos de la primera fila.",
                    "2. Código modular: elíjalo de la lista; la hoja «Instituciones» muestra a qué colegio corresponde.",
                    "3. Nivel, modalidad y tipo de plaza: elíjalos de la lista. Modalidad vacía = EBR.",
                    "4. Tipo de plaza vacío = plaza regular. Si es EIB, indique la lengua (por ejemplo QUECHUA).",
                    "5. Guarde el archivo y súbalo en SICE-DREI → Gestión del concurso → Plazas → Agregar plazas.",
                    "",
                    "Antes de guardar, el sistema le muestra cada fila y marca en rojo lo que haya que corregir;",
                    "puede corregirlo ahí mismo. No se guarda nada hasta que todas las filas estén correctas.",
                    "",
                    "Ejemplo de fila: 2701001 | 0300001 | PRIMARIA | EBR | EDUCACION PRIMARIA | (vacío) | (vacío)",
            };
            for (int i = 0; i < lineas.length; i++) {
                ayuda.value(i, 0, lineas[i]);
            }
            ayuda.style(0, 0).bold().fontSize(13).set();
            ayuda.width(0, 110);

            libro.finish();
            return salida.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void escribirLista(Worksheet hoja, int columna, String titulo, List<String> valores) {
        hoja.value(0, columna, titulo);
        hoja.style(0, columna).bold().set();
        hoja.width(columna, 40);
        for (int i = 0; i < valores.size(); i++) {
            hoja.value(i + 1, columna, valores.get(i));
        }
    }

    private static void lista(Worksheet hoja, int desde, int hasta, int columna, String formula, String mensaje) {
        hoja.range(desde, columna, hasta, columna).validateWithListByFormula(formula).allowBlank(true)
                .showErrorMessage(true).errorTitle("Valor no válido").error(mensaje);
    }
}
