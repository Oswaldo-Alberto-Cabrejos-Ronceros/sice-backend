package pe.gob.dreica.sice.integracion.simulado;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import pe.gob.dreica.sice.integracion.Coordenada;
import pe.gob.dreica.sice.integracion.ServicioReniec.Domicilio;
import pe.gob.dreica.sice.integracion.ServicioReniec.PersonaReniec;

/**
 * Generador determinista de datos ficticios: el mismo DNI produce siempre la misma persona. Así los datos de
 * prueba no dependen de archivos y nunca contienen datos reales.
 * <p>
 * Reglas para probar escenarios (último dígito del DNI):
 * <ul>
 *   <li>5 → SUNEDU no registra el título</li>
 *   <li>7 → registra antecedentes penales</li>
 *   <li>8 → certificado de salud vencido</li>
 *   <li>9 → MINSA no responde (servicio caído)</li>
 *   <li>DNI 4xxxx99x → nacido en el extranjero</li>
 * </ul>
 * La fecha de emisión del DNI simulado es siempre el 15/01/2020.
 */
public final class DatosSimulados {

    public static final LocalDate FECHA_EMISION = LocalDate.of(2020, 1, 15);
    private static final Coordenada ICA = new Coordenada(-14.0678, -75.7286);

    private static final Map<String, String[]> PERSONAS_FIJAS = Map.of(
            "40000001", new String[] {"ROSA", "QUISPE", "HUAMAN"},
            "40000002", new String[] {"LUIS", "MENDOZA", "CCAHUANA"},
            "40000003", new String[] {"ELENA", "TORRES", "PARIONA"});

    private static final List<String> NOMBRES = List.of("MARIA", "JOSE", "CARMEN", "JUAN", "ROSA", "CARLOS", "ANA",
            "JORGE", "LUCIA", "MIGUEL", "PATRICIA", "VICTOR", "SOFIA", "RAUL", "GLADYS", "CESAR", "MILAGROS", "PEDRO",
            "YESENIA", "WILFREDO");
    private static final List<String> APELLIDOS = List.of("QUISPE", "HUAMAN", "MAMANI", "FLORES", "ROJAS", "GARCIA",
            "MENDOZA", "TORRES", "CHAVEZ", "RAMOS", "VARGAS", "CASTILLO", "PARIONA", "CCAHUANA", "ESPINOZA", "SALAZAR",
            "HERNANDEZ", "GUTIERREZ", "PACHAS", "MUNAYCO");
    private static final List<String[]> DISTRITOS = List.of(
            new String[] {"ICA", "ICA"}, new String[] {"PARCONA", "ICA"}, new String[] {"LA TINGUIÑA", "ICA"},
            new String[] {"SUBTANJALLA", "ICA"}, new String[] {"LOS AQUIJES", "ICA"}, new String[] {"SANTIAGO", "ICA"},
            new String[] {"SALAS", "ICA"}, new String[] {"PUEBLO NUEVO", "ICA"});

    public static final List<String> ESPECIALIDADES = List.of("EDUCACION PRIMARIA", "MATEMATICA", "COMUNICACION",
            "EDUCACION INICIAL", "CIENCIA Y TECNOLOGIA");

    private DatosSimulados() {
    }

    public static boolean esDniValido(String dni) {
        return dni != null && dni.matches("\\d{8}") && !dni.startsWith("0000");
    }

    public static PersonaReniec persona(String dni) {
        int s = semilla(dni);
        String[] fija = PERSONAS_FIJAS.get(dni);
        String nombres = fija != null ? fija[0] : NOMBRES.get(s % NOMBRES.size()) + " " + NOMBRES.get((s / 7) % NOMBRES.size());
        String paterno = fija != null ? fija[1] : APELLIDOS.get((s / 3) % APELLIDOS.size());
        String materno = fija != null ? fija[2] : APELLIDOS.get((s / 11) % APELLIDOS.size());
        String[] distrito = DISTRITOS.get(s % DISTRITOS.size());
        // Domicilio dentro de ~30 km de la ciudad de Ica: produce tiempos de traslado de 5 a 70 minutos.
        double dLat = (((s * 37) % 1000) / 1000.0 - 0.5) * 0.45;
        double dLon = (((s * 53) % 1000) / 1000.0 - 0.5) * 0.45;
        var domicilio = new Domicilio("ICA", distrito[1], distrito[0], "CAL. LOS ROSALES " + (100 + s % 900),
                new Coordenada(ICA.latitud() + dLat, ICA.longitud() + dLon));
        boolean extranjero = dni.length() == 8 && dni.substring(5, 7).equals("99");
        return new PersonaReniec(dni, nombres, paterno, materno,
                LocalDate.of(1975 + s % 25, 1 + s % 12, 1 + s % 28), FECHA_EMISION, domicilio,
                extranjero ? "VENEZUELA" : "PERU", extranjero ? null : "ICA");
    }

    public static String especialidad(String dni) {
        return ESPECIALIDADES.get(semilla(dni) % ESPECIALIDADES.size());
    }

    public static int ultimoDigito(String dni) {
        return dni.charAt(dni.length() - 1) - '0';
    }

    private static int semilla(String dni) {
        return Math.abs(dni.hashCode() * 31 + 17) % 100_000;
    }
}
