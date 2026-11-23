package pe.gob.dreica.sice.identidad.dominio;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface RepositorioUsuarios extends JpaRepository<Usuario, UUID> {

    Optional<Usuario> findByDni(String dni);

    boolean existsByDni(String dni);

    @Query("""
            select u from Usuario u
            where :texto = ''
               or u.dni like concat('%', :texto, '%')
               or lower(concat(u.nombres, ' ', u.apellidos)) like lower(concat('%', :texto, '%'))
            """)
    Page<Usuario> buscar(String texto, Pageable pagina);
}
