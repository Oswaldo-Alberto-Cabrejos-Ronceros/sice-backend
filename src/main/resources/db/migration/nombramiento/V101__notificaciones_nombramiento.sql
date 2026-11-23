-- Mensajes propios del concurso de nombramiento (prevalecen sobre las plantillas generales).
insert into plantilla_notificacion (id, tipo_tramite, evento, asunto, cuerpo, canales) values
    (gen_random_uuid(), 'NOMBRAMIENTO_DOCENTE', 'TRANSICION:INSCRIBIR', 'Inscripción registrada: {codigo}',
     'Estimado(a) {nombre}: su inscripción al concurso de nombramiento docente quedó registrada con el expediente {codigo}. Descargue su constancia con código QR (sede, fecha y hora del examen) en {enlace}', 'CORREO,SMS'),
    (gen_random_uuid(), 'NOMBRAMIENTO_DOCENTE', 'TRANSICION:PUBLICAR_APROBADO', 'Aprobó el examen: habilite su expediente',
     'Felicitaciones, {nombre}. Aprobó el examen del concurso. Su expediente digital está habilitado: firme el FUT, cargue sus documentos y preséntelo antes del {venceEn}.' || chr(10) || '{enlace}', 'CORREO,SMS'),
    (gen_random_uuid(), 'NOMBRAMIENTO_DOCENTE', 'TRANSICION:PUBLICAR_DESAPROBADO', 'Resultado del examen del concurso',
     'Estimado(a) {nombre}: {comentario} Su participación en el concurso concluye. Puede consultar su resultado en {enlace}', 'CORREO'),
    (gen_random_uuid(), 'NOMBRAMIENTO_DOCENTE', 'TRANSICION:PRESENTAR_EXPEDIENTE', 'Expediente {codigo} presentado',
     'Su expediente fue presentado y se está verificando con RENIEC, SUNEDU/MINEDU, PNP/PJ y MINSA. Le avisaremos el resultado.' || chr(10) || '{enlace}', 'CORREO'),
    (gen_random_uuid(), 'NOMBRAMIENTO_DOCENTE', 'TRANSICION:OBSERVAR', 'Su expediente {codigo} fue observado',
     'El Comité observó su expediente: {comentario}. Subsane en línea solo los documentos observados antes del {venceEn}.' || chr(10) || '{enlace}', 'CORREO,SMS'),
    (gen_random_uuid(), 'NOMBRAMIENTO_DOCENTE', 'TRANSICION:DECLARAR_CONFORME', 'Expediente conforme',
     'Su expediente {codigo} fue declarado conforme. Espere la publicación del cuadro de méritos.' || chr(10) || '{enlace}', 'CORREO'),
    (gen_random_uuid(), 'NOMBRAMIENTO_DOCENTE', 'TRANSICION:DECLARAR_NO_APTO', 'Resultado de la verificación de su expediente',
     'El Comité declaró no apto su expediente {codigo}. Motivo: {comentario}' || chr(10) || '{enlace}', 'CORREO,SMS'),
    (gen_random_uuid(), 'NOMBRAMIENTO_DOCENTE', 'TRANSICION:ADJUDICAR', 'Plaza adjudicada',
     'Su plaza fue adjudicada y el acta quedó firmada ({comentario}). El Área de Personal proyectará su resolución.' || chr(10) || '{enlace}', 'CORREO,SMS'),
    (gen_random_uuid(), 'NOMBRAMIENTO_DOCENTE', 'TRANSICION:REGISTRAR_SIN_PLAZA', 'Cierre de su turno de adjudicación',
     'Su turno de adjudicación concluyó sin plaza adjudicada. {comentario}' || chr(10) || '{enlace}', 'CORREO,SMS'),
    (gen_random_uuid(), 'NOMBRAMIENTO_DOCENTE', 'TRANSICION:FIRMAR_RESOLUCION', 'Resolución de nombramiento emitida',
     'Se emitió su resolución de nombramiento ({comentario}). Descárguela y firme el acta de toma de posesión al asumir funciones.' || chr(10) || '{enlace}', 'CORREO,SMS'),
    (gen_random_uuid(), 'NOMBRAMIENTO_DOCENTE', 'TRANSICION:TOMAR_POSESION', 'Toma de posesión registrada',
     'Registramos su toma de posesión. Su expediente {codigo} quedó cerrado. ¡Bienvenido(a) a la carrera pública magisterial!', 'CORREO');
-- El paso a "apto para adjudicación" se avisa con el turno asignado (aviso directo del módulo): sin aviso genérico.
insert into plantilla_notificacion (id, tipo_tramite, evento, asunto, cuerpo, canales, silenciada) values
    (gen_random_uuid(), 'NOMBRAMIENTO_DOCENTE', 'TRANSICION:HABILITAR_ADJUDICACION', '-', '-', '', true);
