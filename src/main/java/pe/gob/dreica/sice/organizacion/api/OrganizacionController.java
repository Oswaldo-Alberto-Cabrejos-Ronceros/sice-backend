package pe.gob.dreica.sice.organizacion.api;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pe.gob.dreica.sice.organizacion.DirectorioUnidades.UnidadResumen;
import pe.gob.dreica.sice.organizacion.aplicacion.ServiciosOrganizacion;
import pe.gob.dreica.sice.organizacion.dominio.Feriado;

@RestController
@Tag(name = "Organización")
class OrganizacionController {

    private final ServiciosOrganizacion servicio;

    OrganizacionController(ServiciosOrganizacion servicio) {
        this.servicio = servicio;
    }

    @GetMapping("/api/unidades")
    List<UnidadResumen> unidades() {
        return servicio.todas();
    }

    @GetMapping("/api/admin/feriados")
    @PreAuthorize("hasAuthority('ORGANIZACION_ADMINISTRAR')")
    List<FeriadoDto> feriados(@RequestParam int anio) {
        return servicio.feriados(anio).stream().map(FeriadoDto::de).toList();
    }

    @PostMapping("/api/admin/feriados")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('ORGANIZACION_ADMINISTRAR')")
    FeriadoDto registrar(@Valid @RequestBody NuevoFeriado dto) {
        return FeriadoDto.de(servicio.registrarFeriado(dto.fecha(), dto.descripcion(), dto.ambito()));
    }

    @DeleteMapping("/api/admin/feriados/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('ORGANIZACION_ADMINISTRAR')")
    void eliminar(@PathVariable UUID id) {
        servicio.eliminarFeriado(id);
    }

    record FeriadoDto(UUID id, LocalDate fecha, String descripcion, String ambito) {
        static FeriadoDto de(Feriado f) {
            return new FeriadoDto(f.getId(), f.getFecha(), f.getDescripcion(), f.getAmbito());
        }
    }

    record NuevoFeriado(@NotNull LocalDate fecha, @NotBlank @Size(max = 120) String descripcion,
            @NotBlank @Pattern(regexp = "NACIONAL|REGIONAL") String ambito) {
    }
}
