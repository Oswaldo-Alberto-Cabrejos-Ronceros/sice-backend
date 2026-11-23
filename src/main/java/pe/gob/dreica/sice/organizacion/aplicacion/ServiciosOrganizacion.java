package pe.gob.dreica.sice.organizacion.aplicacion;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.gob.dreica.sice.compartido.config.ConfigReloj;
import pe.gob.dreica.sice.compartido.error.ConflictoException;
import pe.gob.dreica.sice.organizacion.CalendarioHabil;
import pe.gob.dreica.sice.organizacion.DirectorioUnidades;
import pe.gob.dreica.sice.organizacion.UnidadPlazo;
import pe.gob.dreica.sice.organizacion.dominio.Calendario;
import pe.gob.dreica.sice.organizacion.dominio.Feriado;
import pe.gob.dreica.sice.organizacion.dominio.RepositorioFeriados;
import pe.gob.dreica.sice.organizacion.dominio.RepositorioUnidades;
import pe.gob.dreica.sice.organizacion.dominio.UnidadOrganica;

@Service
@Transactional(readOnly = true)
public class ServiciosOrganizacion implements CalendarioHabil, DirectorioUnidades {

    private final RepositorioUnidades unidades;
    private final RepositorioFeriados feriados;
    private final Calendario calendario;

    public ServiciosOrganizacion(RepositorioUnidades unidades, RepositorioFeriados feriados) {
        this.unidades = unidades;
        this.feriados = feriados;
        this.calendario = new Calendario(feriados::existsByFecha, ConfigReloj.ZONA_LIMA);
    }

    @Override
    public boolean esHabil(LocalDate fecha) {
        return calendario.esHabil(fecha);
    }

    @Override
    public Instant vencimiento(Instant desde, int cantidad, UnidadPlazo unidad) {
        return calendario.vencimiento(desde, cantidad, unidad);
    }

    @Override
    public int diasHabilesEntre(Instant desde, Instant hasta) {
        return calendario.diasHabilesEntre(desde, hasta);
    }

    @Override
    public Optional<UnidadResumen> porId(UUID id) {
        return unidades.findById(id).map(ServiciosOrganizacion::resumen);
    }

    @Override
    public Optional<UnidadResumen> porCodigo(String codigo) {
        return unidades.findByCodigo(codigo).map(ServiciosOrganizacion::resumen);
    }

    @Override
    public List<UnidadResumen> todas() {
        return unidades.findByActivaTrueOrderByCodigo().stream().map(ServiciosOrganizacion::resumen).toList();
    }

    public List<Feriado> feriados(int anio) {
        return feriados.findByFechaBetweenOrderByFecha(LocalDate.of(anio, 1, 1), LocalDate.of(anio, 12, 31));
    }

    @Transactional
    public Feriado registrarFeriado(LocalDate fecha, String descripcion, String ambito) {
        if (feriados.existsByFecha(fecha)) {
            throw new ConflictoException("feriado-duplicado", "Ya existe un feriado en la fecha " + fecha + ".");
        }
        return feriados.save(new Feriado(fecha, descripcion, ambito));
    }

    @Transactional
    public void eliminarFeriado(UUID id) {
        feriados.deleteById(id);
    }

    private static UnidadResumen resumen(UnidadOrganica u) {
        return new UnidadResumen(u.getId(), u.getCodigo(), u.getNombre(), u.getTipo(), u.getPadreId());
    }
}
