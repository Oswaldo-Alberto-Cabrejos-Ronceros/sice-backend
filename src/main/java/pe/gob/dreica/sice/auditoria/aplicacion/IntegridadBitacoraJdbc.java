package pe.gob.dreica.sice.auditoria.aplicacion;

import java.time.LocalDate;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.gob.dreica.sice.auditoria.IntegridadBitacora;

@Service
@Transactional(readOnly = true)
class IntegridadBitacoraJdbc implements IntegridadBitacora {

    private final VerificadorCadena verificador;
    private final JdbcClient jdbc;

    IntegridadBitacoraJdbc(VerificadorCadena verificador, JdbcClient jdbc) {
        this.verificador = verificador;
        this.jdbc = jdbc;
    }

    @Override
    public Resumen resumen() {
        long total = jdbc.sql("select count(*) from evento_auditoria").query(Long.class).single();
        var r = verificador.recorrer();
        return new Resumen(total, r.eventosVerificados(), r.integra(), r.primerEslabonRoto(), r.verificadoEn());
    }

    @Override
    public List<Ancla> anclasDiarias(LocalDate desde) {
        return jdbc.sql("""
                select d.fecha, d.eventos, d.ultima, e.hash
                from (select (sello_tiempo at time zone 'America/Lima')::date as fecha, count(*) as eventos, max(secuencia) as ultima
                      from evento_auditoria
                      where (sello_tiempo at time zone 'America/Lima')::date >= ?
                      group by 1) d
                join evento_auditoria e on e.secuencia = d.ultima
                order by d.fecha
                """).param(desde)
                .query((rs, i) -> new Ancla(rs.getObject(1, LocalDate.class), rs.getLong(2), rs.getLong(3), rs.getString(4)))
                .list();
    }
}
