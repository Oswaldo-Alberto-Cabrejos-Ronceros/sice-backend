package pe.gob.dreica.sice.indicadores.dominio;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface RepositorioLineaBase extends JpaRepository<LineaBaseExpediente, UUID> {

    List<LineaBaseExpediente> findByTipoTramiteOrderByAbiertoEn(String tipoTramite);

    boolean existsByCodigoReferencia(String codigoReferencia);

    long deleteByTipoTramite(String tipoTramite);

    @Query("select l.tipoTramite, count(l), min(l.abiertoEn), max(l.abiertoEn) from LineaBaseExpediente l group by l.tipoTramite")
    List<Object[]> resumen();
}
