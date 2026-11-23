package pe.gob.dreica.sice.organizacion.dominio;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RepositorioFeriados extends JpaRepository<Feriado, UUID> {

    boolean existsByFecha(LocalDate fecha);

    List<Feriado> findByFechaBetweenOrderByFecha(LocalDate desde, LocalDate hasta);
}
