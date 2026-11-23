package pe.gob.dreica.sice.nombramiento.dominio;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface RepositorioInstituciones extends JpaRepository<InstitucionEducativa, UUID> {
    Optional<InstitucionEducativa> findByCodigoModular(String codigoModular);

    List<InstitucionEducativa> findByCodigoModularIn(Collection<String> codigosModulares);

    /** Para el autocompletado: por inicio del código modular o por parte del nombre o distrito. */
    @Query("""
            select i from InstitucionEducativa i
            where i.codigoModular like concat(:texto, '%')
               or lower(i.nombre) like lower(concat('%', :texto, '%'))
               or lower(i.distrito) like lower(concat('%', :texto, '%'))
            order by i.codigoModular""")
    List<InstitucionEducativa> buscar(String texto, Pageable pagina);
}
