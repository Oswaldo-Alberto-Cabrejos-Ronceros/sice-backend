package pe.gob.dreica.sice.tramite.dominio;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

/** Definición versionada de un flujo. Un expediente queda ligado a la versión con la que nació. */
@Entity
@Table(name = "tipo_tramite")
public class TipoTramite {

    @Id
    private UUID id;
    private String codigo;
    private int version;
    private String nombre;
    private String sigla;
    private String descripcion;
    private boolean activo;
    private UUID unidadInicialId;
    private boolean permiteInicioCiudadano;
    private Instant creadoEn;

    @OneToMany(mappedBy = "tipoTramite", cascade = CascadeType.ALL)
    private List<Estado> estados = new ArrayList<>();
    @OneToMany(mappedBy = "tipoTramite", cascade = CascadeType.ALL)
    private List<Transicion> transiciones = new ArrayList<>();
    @OneToMany(mappedBy = "tipoTramite", cascade = CascadeType.ALL)
    private List<RequisitoDocumental> requisitos = new ArrayList<>();
    @OneToMany(mappedBy = "tipoTramite", cascade = CascadeType.ALL)
    private List<Hito> hitos = new ArrayList<>();

    protected TipoTramite() {
    }

    public TipoTramite(String codigo, int version, String nombre, String sigla, String descripcion,
            UUID unidadInicialId, boolean permiteInicioCiudadano, Instant creadoEn) {
        this.id = UUID.randomUUID();
        this.codigo = codigo;
        this.version = version;
        this.nombre = nombre;
        this.sigla = sigla;
        this.descripcion = descripcion;
        this.unidadInicialId = unidadInicialId;
        this.permiteInicioCiudadano = permiteInicioCiudadano;
        this.activo = true;
        this.creadoEn = creadoEn;
    }

    public void desactivar() {
        this.activo = false;
    }

    public Estado estadoInicial() {
        return estados.stream().filter(Estado::isEsInicial).findFirst()
                .orElseThrow(() -> new IllegalStateException("El tipo " + codigo + " no tiene estado inicial"));
    }

    public Optional<Estado> estado(String codigoEstado) {
        return estados.stream().filter(e -> e.getCodigo().equals(codigoEstado)).findFirst();
    }

    public Optional<Hito> hito(String codigoHito) {
        return hitos.stream().filter(h -> h.getCodigo().equals(codigoHito)).findFirst();
    }

    public List<Transicion> transicionesDesde(Estado origen) {
        return transiciones.stream()
                .filter(t -> t.getOrigen().getId().equals(origen.getId()))
                .sorted(Comparator.comparingInt(Transicion::getOrden))
                .toList();
    }

    public List<RequisitoDocumental> requisitosOrdenados() {
        return requisitos.stream().sorted(Comparator.comparingInt(RequisitoDocumental::getOrden)).toList();
    }

    public UUID getId() {
        return id;
    }

    public String getCodigo() {
        return codigo;
    }

    public int getVersion() {
        return version;
    }

    public String getNombre() {
        return nombre;
    }

    public String getSigla() {
        return sigla;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public boolean isActivo() {
        return activo;
    }

    public UUID getUnidadInicialId() {
        return unidadInicialId;
    }

    public boolean isPermiteInicioCiudadano() {
        return permiteInicioCiudadano;
    }

    public Instant getCreadoEn() {
        return creadoEn;
    }

    public List<Estado> getEstados() {
        return estados;
    }

    public List<Transicion> getTransiciones() {
        return transiciones;
    }

    public List<RequisitoDocumental> getRequisitos() {
        return requisitos;
    }

    public List<Hito> getHitos() {
        return hitos;
    }
}
