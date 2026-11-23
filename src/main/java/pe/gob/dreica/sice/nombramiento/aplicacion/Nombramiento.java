package pe.gob.dreica.sice.nombramiento.aplicacion;

import java.util.List;
import java.util.Set;

/** Códigos del flujo NOMBRAMIENTO_DOCENTE configurado en V100__nombramiento.sql. */
public final class Nombramiento {

    public static final String TIPO = "NOMBRAMIENTO_DOCENTE";

    public static final class Estado {
        public static final String REGISTRO = "REGISTRO";
        public static final String INSCRITO = "INSCRITO";
        public static final String NO_APROBO = "NO_APROBO";
        public static final String EXPEDIENTE_HABILITADO = "EXPEDIENTE_HABILITADO";
        public static final String NO_PRESENTO = "NO_PRESENTO";
        public static final String EN_VERIFICACION = "EN_VERIFICACION";
        public static final String OBSERVADO = "OBSERVADO";
        public static final String VERIFICADO = "VERIFICADO";
        public static final String NO_APTO = "NO_APTO";
        public static final String APTO_ADJUDICACION = "APTO_ADJUDICACION";
        public static final String ADJUDICADO = "ADJUDICADO";
        public static final String SIN_PLAZA = "SIN_PLAZA";
        public static final String RESOLUCION_EMITIDA = "RESOLUCION_EMITIDA";
        public static final String NOMBRADO = "NOMBRADO";

        private Estado() {
        }
    }

    public static final class Accion {
        public static final String INSCRIBIR = "INSCRIBIR";
        public static final String PUBLICAR_APROBADO = "PUBLICAR_APROBADO";
        public static final String PUBLICAR_DESAPROBADO = "PUBLICAR_DESAPROBADO";
        public static final String PRESENTAR_EXPEDIENTE = "PRESENTAR_EXPEDIENTE";
        public static final String DECLARAR_NO_PRESENTADO = "DECLARAR_NO_PRESENTADO";
        public static final String OBSERVAR = "OBSERVAR";
        public static final String SUBSANAR = "SUBSANAR";
        public static final String DECLARAR_CONFORME = "DECLARAR_CONFORME";
        public static final String DECLARAR_NO_APTO = "DECLARAR_NO_APTO";
        public static final String HABILITAR_ADJUDICACION = "HABILITAR_ADJUDICACION";
        public static final String ADJUDICAR = "ADJUDICAR";
        public static final String REGISTRAR_SIN_PLAZA = "REGISTRAR_SIN_PLAZA";
        public static final String FIRMAR_RESOLUCION = "FIRMAR_RESOLUCION";
        public static final String TOMAR_POSESION = "TOMAR_POSESION";

        private Accion() {
        }
    }

    public static final class Requisito {
        public static final String FUT = "FUT";
        public static final String DECLARACIONES_JURADAS = "DECLARACIONES_JURADAS";
        public static final String DNI = "DNI";
        public static final String TITULO = "TITULO";
        public static final String CERTIFICADO_ESTUDIOS = "CERTIFICADO_ESTUDIOS";
        public static final String SEGUNDA_ESPECIALIDAD = "SEGUNDA_ESPECIALIDAD";
        public static final String CERTIFICADO_SALUD = "CERTIFICADO_SALUD";
        public static final String ANTECEDENTES_PENALES = "ANTECEDENTES_PENALES";
        public static final String LENGUA_MATERNA = "LENGUA_MATERNA";
        public static final String APROBACION_ECLESIASTICA = "APROBACION_ECLESIASTICA";
        public static final String PARTIDA_NACIMIENTO = "PARTIDA_NACIMIENTO";
        public static final String CONADIS = "CONADIS";
        public static final String LICENCIA_FFAA = "LICENCIA_FFAA";

        /** Se generan y firman en línea; no se cargan como archivo. */
        public static final Set<String> FIRMADOS_EN_LINEA = Set.of(FUT, DECLARACIONES_JURADAS);

        public static final List<String> TODOS = List.of(FUT, DECLARACIONES_JURADAS, DNI, TITULO, CERTIFICADO_ESTUDIOS,
                SEGUNDA_ESPECIALIDAD, CERTIFICADO_SALUD, ANTECEDENTES_PENALES, LENGUA_MATERNA, APROBACION_ECLESIASTICA,
                PARTIDA_NACIMIENTO, CONADIS, LICENCIA_FFAA);

        private Requisito() {
        }
    }

    /** Documentos generados por el sistema dentro del expediente. */
    public static final class Generado {
        public static final String CONSTANCIA = "CONSTANCIA_INSCRIPCION";
        public static final String ACTA_ADJUDICACION = "ACTA_ADJUDICACION";
        public static final String PROYECTO_RESOLUCION = "PROYECTO_RESOLUCION";
        public static final String RESOLUCION = "RESOLUCION_NOMBRAMIENTO";
        public static final String ACTA_TOMA_POSESION = "ACTA_TOMA_POSESION";

        private Generado() {
        }
    }

    public static final class Permiso {
        public static final String POSTULAR = "NOMBRAMIENTO_POSTULAR";
        public static final String GESTIONAR = "NOMBRAMIENTO_GESTIONAR";
        public static final String RESULTADOS = "NOMBRAMIENTO_RESULTADOS";
        public static final String VERIFICAR = "NOMBRAMIENTO_VERIFICAR";
        public static final String ASISTIDA = "NOMBRAMIENTO_ADJUDICACION_ASISTIDA";
        public static final String PROYECTAR = "NOMBRAMIENTO_RESOLUCION_PROYECTAR";
        public static final String FIRMAR = "NOMBRAMIENTO_RESOLUCION_FIRMAR";
        public static final String ESCALAFON = "NOMBRAMIENTO_ESCALAFON";

        private Permiso() {
        }
    }

    public static final class Proposito {
        public static final String DJ_INSCRIPCION = "DJ_INSCRIPCION";
        public static final String FUT_DJ = "FIRMA_FUT_DJ";
        public static final String ACTA = "FIRMA_ACTA_ADJUDICACION";
        public static final String TOMA_POSESION = "FIRMA_TOMA_POSESION";
        public static final Set<String> TODOS = Set.of(DJ_INSCRIPCION, FUT_DJ, ACTA, TOMA_POSESION);

        private Proposito() {
        }
    }

    private Nombramiento() {
    }
}
