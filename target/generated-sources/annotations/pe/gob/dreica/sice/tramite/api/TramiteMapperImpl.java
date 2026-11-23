package pe.gob.dreica.sice.tramite.api;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.processing.Generated;
import org.springframework.stereotype.Component;
import pe.gob.dreica.sice.documento.GestorDocumentos;
import pe.gob.dreica.sice.organizacion.UnidadPlazo;
import pe.gob.dreica.sice.tramite.dominio.CargoElectronico;
import pe.gob.dreica.sice.tramite.dominio.DefinicionFlujo;
import pe.gob.dreica.sice.tramite.dominio.Estado;
import pe.gob.dreica.sice.tramite.dominio.Expediente;
import pe.gob.dreica.sice.tramite.dominio.Hito;
import pe.gob.dreica.sice.tramite.dominio.PlazoSla;
import pe.gob.dreica.sice.tramite.dominio.RequisitoDocumental;
import pe.gob.dreica.sice.tramite.dominio.TipoTramite;
import pe.gob.dreica.sice.tramite.dominio.Transicion;

@Generated(
    value = "org.mapstruct.ap.MappingProcessor",
    date = "2026-11-22T21:29:55-0500",
    comments = "version: 1.6.3, compiler: javac, environment: Java 25.0.2 (Oracle Corporation)"
)
@Component
class TramiteMapperImpl implements TramiteMapper {

    @Override
    public DtosTramite.ExpedienteFila fila(Expediente e, Instant ahora) {
        if ( e == null && ahora == null ) {
            return null;
        }

        String tipoTramite = null;
        String estado = null;
        String estadoCodigo = null;
        UUID id = null;
        String codigo = null;
        String asunto = null;
        Instant abiertoEn = null;
        Instant venceEn = null;
        if ( e != null ) {
            tipoTramite = eTipoTramiteNombre( e );
            estado = eEstadoNombre( e );
            estadoCodigo = eEstadoCodigo( e );
            id = e.getId();
            codigo = e.getCodigo();
            asunto = e.getAsunto();
            abiertoEn = e.getAbiertoEn();
            venceEn = e.getVenceEn();
        }

        boolean vencido = e.vencido(ahora);
        boolean cerrado = e.cerrado();

        DtosTramite.ExpedienteFila expedienteFila = new DtosTramite.ExpedienteFila( id, codigo, tipoTramite, asunto, estado, estadoCodigo, abiertoEn, venceEn, vencido, cerrado );

        return expedienteFila;
    }

    @Override
    public DtosTramite.CargoDto cargo(CargoElectronico c) {
        if ( c == null ) {
            return null;
        }

        UUID id = null;
        String numeroRegistro = null;
        String motivo = null;
        Instant emitidoEn = null;
        UUID versionDocumentoId = null;
        String sha256 = null;

        id = c.getId();
        numeroRegistro = c.getNumeroRegistro();
        motivo = c.getMotivo();
        emitidoEn = c.getEmitidoEn();
        versionDocumentoId = c.getVersionDocumentoId();
        sha256 = c.getSha256();

        DtosTramite.CargoDto cargoDto = new DtosTramite.CargoDto( id, numeroRegistro, motivo, emitidoEn, versionDocumentoId, sha256 );

        return cargoDto;
    }

    @Override
    public DtosTramite.DocumentoDto documento(GestorDocumentos.DocumentoResumen d) {
        if ( d == null ) {
            return null;
        }

        UUID documentoId = null;
        String requisitoCodigo = null;
        boolean generado = false;
        List<DtosTramite.VersionDto> versiones = null;

        documentoId = d.documentoId();
        requisitoCodigo = d.requisitoCodigo();
        generado = d.generado();
        versiones = versionResumenListToVersionDtoList( d.versiones() );

        DtosTramite.DocumentoDto documentoDto = new DtosTramite.DocumentoDto( documentoId, requisitoCodigo, generado, versiones );

        return documentoDto;
    }

    @Override
    public DtosTramite.VersionDto version(GestorDocumentos.VersionResumen v) {
        if ( v == null ) {
            return null;
        }

        UUID versionId = null;
        int numero = 0;
        String nombreArchivo = null;
        long tamano = 0L;
        String sha256 = null;
        Instant cargadoEn = null;

        versionId = v.versionId();
        numero = v.numero();
        nombreArchivo = v.nombreArchivo();
        tamano = v.tamano();
        sha256 = v.sha256();
        cargadoEn = v.cargadoEn();

        DtosTramite.VersionDto versionDto = new DtosTramite.VersionDto( versionId, numero, nombreArchivo, tamano, sha256, cargadoEn );

        return versionDto;
    }

    @Override
    public DtosTramite.TipoTramiteResumen resumen(TipoTramite t) {
        if ( t == null ) {
            return null;
        }

        UUID id = null;
        String codigo = null;
        int version = 0;
        String nombre = null;
        String sigla = null;
        boolean activo = false;
        boolean permiteInicioCiudadano = false;

        id = t.getId();
        codigo = t.getCodigo();
        version = t.getVersion();
        nombre = t.getNombre();
        sigla = t.getSigla();
        activo = t.isActivo();
        permiteInicioCiudadano = t.isPermiteInicioCiudadano();

        DtosTramite.TipoTramiteResumen tipoTramiteResumen = new DtosTramite.TipoTramiteResumen( id, codigo, version, nombre, sigla, activo, permiteInicioCiudadano );

        return tipoTramiteResumen;
    }

    @Override
    public DtosTramite.TipoTramiteDetalle detalle(TipoTramite t) {
        if ( t == null ) {
            return null;
        }

        UUID id = null;
        String codigo = null;
        int version = 0;
        String nombre = null;
        String sigla = null;
        String descripcion = null;
        boolean activo = false;
        boolean permiteInicioCiudadano = false;
        List<DtosTramite.EstadoDto> estados = null;
        List<DtosTramite.TransicionDto> transiciones = null;
        List<DtosTramite.RequisitoDto> requisitos = null;
        List<DtosTramite.HitoDto> hitos = null;

        id = t.getId();
        codigo = t.getCodigo();
        version = t.getVersion();
        nombre = t.getNombre();
        sigla = t.getSigla();
        descripcion = t.getDescripcion();
        activo = t.isActivo();
        permiteInicioCiudadano = t.isPermiteInicioCiudadano();
        estados = estadoListToEstadoDtoList( t.getEstados() );
        transiciones = transicionListToTransicionDtoList( t.getTransiciones() );
        requisitos = requisitoDocumentalListToRequisitoDtoList( t.getRequisitos() );
        hitos = hitoListToHitoDtoList( t.getHitos() );

        DtosTramite.TipoTramiteDetalle tipoTramiteDetalle = new DtosTramite.TipoTramiteDetalle( id, codigo, version, nombre, sigla, descripcion, activo, permiteInicioCiudadano, estados, transiciones, requisitos, hitos );

        return tipoTramiteDetalle;
    }

    @Override
    public DtosTramite.EstadoDto estado(Estado e) {
        if ( e == null ) {
            return null;
        }

        boolean inicial = false;
        Integer plazoCantidad = null;
        UnidadPlazo plazoUnidad = null;
        String codigo = null;
        String nombre = null;
        boolean esFinal = false;
        boolean publico = false;
        boolean atiendeSolicitante = false;

        inicial = e.isEsInicial();
        plazoCantidad = ePlazoCantidad( e );
        plazoUnidad = ePlazoUnidad( e );
        codigo = e.getCodigo();
        nombre = e.getNombre();
        esFinal = e.isEsFinal();
        publico = e.isPublico();
        atiendeSolicitante = e.isAtiendeSolicitante();

        DtosTramite.EstadoDto estadoDto = new DtosTramite.EstadoDto( codigo, nombre, inicial, esFinal, publico, atiendeSolicitante, plazoCantidad, plazoUnidad );

        return estadoDto;
    }

    @Override
    public DtosTramite.TransicionDto transicion(Transicion t) {
        if ( t == null ) {
            return null;
        }

        String accion = null;
        String origen = null;
        String destino = null;
        String permiso = null;
        String hito = null;
        String nombre = null;
        boolean soloSolicitante = false;
        boolean requiereChecklistCompleto = false;
        boolean requiereComentario = false;
        boolean emiteCargo = false;

        accion = t.getCodigoAccion();
        origen = tOrigenCodigo( t );
        destino = tDestinoCodigo( t );
        permiso = t.getPermisoRequerido();
        hito = tHitoCodigo( t );
        nombre = t.getNombre();
        soloSolicitante = t.isSoloSolicitante();
        requiereChecklistCompleto = t.isRequiereChecklistCompleto();
        requiereComentario = t.isRequiereComentario();
        emiteCargo = t.isEmiteCargo();

        DtosTramite.TransicionDto transicionDto = new DtosTramite.TransicionDto( accion, nombre, origen, destino, permiso, soloSolicitante, requiereChecklistCompleto, requiereComentario, emiteCargo, hito );

        return transicionDto;
    }

    @Override
    public DtosTramite.RequisitoDto requisito(RequisitoDocumental r) {
        if ( r == null ) {
            return null;
        }

        String codigo = null;
        String nombre = null;
        String descripcion = null;
        boolean obligatorio = false;
        String condicion = null;
        String servicioVerificacion = null;

        codigo = r.getCodigo();
        nombre = r.getNombre();
        descripcion = r.getDescripcion();
        obligatorio = r.isObligatorio();
        condicion = r.getCondicion();
        servicioVerificacion = r.getServicioVerificacion();

        DtosTramite.RequisitoDto requisitoDto = new DtosTramite.RequisitoDto( codigo, nombre, descripcion, obligatorio, condicion, servicioVerificacion );

        return requisitoDto;
    }

    @Override
    public DtosTramite.HitoDto hito(Hito h) {
        if ( h == null ) {
            return null;
        }

        String codigo = null;
        String nombre = null;

        codigo = h.getCodigo();
        nombre = h.getNombre();

        DtosTramite.HitoDto hitoDto = new DtosTramite.HitoDto( codigo, nombre );

        return hitoDto;
    }

    @Override
    public DefinicionFlujo definicion(DtosTramite.DefinicionDto dto) {
        if ( dto == null ) {
            return null;
        }

        String codigo = null;
        String nombre = null;
        String sigla = null;
        String descripcion = null;
        String unidadInicialCodigo = null;
        boolean permiteInicioCiudadano = false;
        List<DefinicionFlujo.EstadoDef> estados = null;
        List<DefinicionFlujo.HitoDef> hitos = null;
        List<DefinicionFlujo.TransicionDef> transiciones = null;
        List<DefinicionFlujo.RequisitoDef> requisitos = null;

        codigo = dto.codigo();
        nombre = dto.nombre();
        sigla = dto.sigla();
        descripcion = dto.descripcion();
        unidadInicialCodigo = dto.unidadInicialCodigo();
        permiteInicioCiudadano = dto.permiteInicioCiudadano();
        estados = estadoEntradaListToEstadoDefList( dto.estados() );
        hitos = hitoDtoListToHitoDefList( dto.hitos() );
        transiciones = transicionEntradaListToTransicionDefList( dto.transiciones() );
        requisitos = requisitoEntradaListToRequisitoDefList( dto.requisitos() );

        DefinicionFlujo definicionFlujo = new DefinicionFlujo( codigo, nombre, sigla, descripcion, unidadInicialCodigo, permiteInicioCiudadano, estados, hitos, transiciones, requisitos );

        return definicionFlujo;
    }

    private String eTipoTramiteNombre(Expediente expediente) {
        TipoTramite tipoTramite = expediente.getTipoTramite();
        if ( tipoTramite == null ) {
            return null;
        }
        return tipoTramite.getNombre();
    }

    private String eEstadoNombre(Expediente expediente) {
        Estado estado = expediente.getEstado();
        if ( estado == null ) {
            return null;
        }
        return estado.getNombre();
    }

    private String eEstadoCodigo(Expediente expediente) {
        Estado estado = expediente.getEstado();
        if ( estado == null ) {
            return null;
        }
        return estado.getCodigo();
    }

    protected List<DtosTramite.VersionDto> versionResumenListToVersionDtoList(List<GestorDocumentos.VersionResumen> list) {
        if ( list == null ) {
            return null;
        }

        List<DtosTramite.VersionDto> list1 = new ArrayList<DtosTramite.VersionDto>( list.size() );
        for ( GestorDocumentos.VersionResumen versionResumen : list ) {
            list1.add( version( versionResumen ) );
        }

        return list1;
    }

    protected List<DtosTramite.EstadoDto> estadoListToEstadoDtoList(List<Estado> list) {
        if ( list == null ) {
            return null;
        }

        List<DtosTramite.EstadoDto> list1 = new ArrayList<DtosTramite.EstadoDto>( list.size() );
        for ( Estado estado : list ) {
            list1.add( estado( estado ) );
        }

        return list1;
    }

    protected List<DtosTramite.TransicionDto> transicionListToTransicionDtoList(List<Transicion> list) {
        if ( list == null ) {
            return null;
        }

        List<DtosTramite.TransicionDto> list1 = new ArrayList<DtosTramite.TransicionDto>( list.size() );
        for ( Transicion transicion : list ) {
            list1.add( transicion( transicion ) );
        }

        return list1;
    }

    protected List<DtosTramite.RequisitoDto> requisitoDocumentalListToRequisitoDtoList(List<RequisitoDocumental> list) {
        if ( list == null ) {
            return null;
        }

        List<DtosTramite.RequisitoDto> list1 = new ArrayList<DtosTramite.RequisitoDto>( list.size() );
        for ( RequisitoDocumental requisitoDocumental : list ) {
            list1.add( requisito( requisitoDocumental ) );
        }

        return list1;
    }

    protected List<DtosTramite.HitoDto> hitoListToHitoDtoList(List<Hito> list) {
        if ( list == null ) {
            return null;
        }

        List<DtosTramite.HitoDto> list1 = new ArrayList<DtosTramite.HitoDto>( list.size() );
        for ( Hito hito : list ) {
            list1.add( hito( hito ) );
        }

        return list1;
    }

    private Integer ePlazoCantidad(Estado estado) {
        PlazoSla plazo = estado.getPlazo();
        if ( plazo == null ) {
            return null;
        }
        return plazo.getCantidad();
    }

    private UnidadPlazo ePlazoUnidad(Estado estado) {
        PlazoSla plazo = estado.getPlazo();
        if ( plazo == null ) {
            return null;
        }
        return plazo.getUnidad();
    }

    private String tOrigenCodigo(Transicion transicion) {
        Estado origen = transicion.getOrigen();
        if ( origen == null ) {
            return null;
        }
        return origen.getCodigo();
    }

    private String tDestinoCodigo(Transicion transicion) {
        Estado destino = transicion.getDestino();
        if ( destino == null ) {
            return null;
        }
        return destino.getCodigo();
    }

    private String tHitoCodigo(Transicion transicion) {
        Hito hito = transicion.getHito();
        if ( hito == null ) {
            return null;
        }
        return hito.getCodigo();
    }

    protected DefinicionFlujo.EstadoDef estadoEntradaToEstadoDef(DtosTramite.EstadoEntrada estadoEntrada) {
        if ( estadoEntrada == null ) {
            return null;
        }

        String codigo = null;
        String nombre = null;
        boolean inicial = false;
        boolean esFinal = false;
        boolean publico = false;
        boolean atiendeSolicitante = false;
        Integer plazoCantidad = null;
        UnidadPlazo plazoUnidad = null;
        Integer alertaPrevia = null;

        codigo = estadoEntrada.codigo();
        nombre = estadoEntrada.nombre();
        inicial = estadoEntrada.inicial();
        esFinal = estadoEntrada.esFinal();
        publico = estadoEntrada.publico();
        atiendeSolicitante = estadoEntrada.atiendeSolicitante();
        plazoCantidad = estadoEntrada.plazoCantidad();
        plazoUnidad = estadoEntrada.plazoUnidad();
        alertaPrevia = estadoEntrada.alertaPrevia();

        DefinicionFlujo.EstadoDef estadoDef = new DefinicionFlujo.EstadoDef( codigo, nombre, inicial, esFinal, publico, atiendeSolicitante, plazoCantidad, plazoUnidad, alertaPrevia );

        return estadoDef;
    }

    protected List<DefinicionFlujo.EstadoDef> estadoEntradaListToEstadoDefList(List<DtosTramite.EstadoEntrada> list) {
        if ( list == null ) {
            return null;
        }

        List<DefinicionFlujo.EstadoDef> list1 = new ArrayList<DefinicionFlujo.EstadoDef>( list.size() );
        for ( DtosTramite.EstadoEntrada estadoEntrada : list ) {
            list1.add( estadoEntradaToEstadoDef( estadoEntrada ) );
        }

        return list1;
    }

    protected DefinicionFlujo.HitoDef hitoDtoToHitoDef(DtosTramite.HitoDto hitoDto) {
        if ( hitoDto == null ) {
            return null;
        }

        String codigo = null;
        String nombre = null;

        codigo = hitoDto.codigo();
        nombre = hitoDto.nombre();

        DefinicionFlujo.HitoDef hitoDef = new DefinicionFlujo.HitoDef( codigo, nombre );

        return hitoDef;
    }

    protected List<DefinicionFlujo.HitoDef> hitoDtoListToHitoDefList(List<DtosTramite.HitoDto> list) {
        if ( list == null ) {
            return null;
        }

        List<DefinicionFlujo.HitoDef> list1 = new ArrayList<DefinicionFlujo.HitoDef>( list.size() );
        for ( DtosTramite.HitoDto hitoDto : list ) {
            list1.add( hitoDtoToHitoDef( hitoDto ) );
        }

        return list1;
    }

    protected DefinicionFlujo.TransicionDef transicionEntradaToTransicionDef(DtosTramite.TransicionEntrada transicionEntrada) {
        if ( transicionEntrada == null ) {
            return null;
        }

        String accion = null;
        String nombre = null;
        String origen = null;
        String destino = null;
        String permiso = null;
        boolean soloSolicitante = false;
        boolean requiereChecklistCompleto = false;
        boolean requiereComentario = false;
        boolean emiteCargo = false;
        String hito = null;

        accion = transicionEntrada.accion();
        nombre = transicionEntrada.nombre();
        origen = transicionEntrada.origen();
        destino = transicionEntrada.destino();
        permiso = transicionEntrada.permiso();
        soloSolicitante = transicionEntrada.soloSolicitante();
        requiereChecklistCompleto = transicionEntrada.requiereChecklistCompleto();
        requiereComentario = transicionEntrada.requiereComentario();
        emiteCargo = transicionEntrada.emiteCargo();
        hito = transicionEntrada.hito();

        DefinicionFlujo.TransicionDef transicionDef = new DefinicionFlujo.TransicionDef( accion, nombre, origen, destino, permiso, soloSolicitante, requiereChecklistCompleto, requiereComentario, emiteCargo, hito );

        return transicionDef;
    }

    protected List<DefinicionFlujo.TransicionDef> transicionEntradaListToTransicionDefList(List<DtosTramite.TransicionEntrada> list) {
        if ( list == null ) {
            return null;
        }

        List<DefinicionFlujo.TransicionDef> list1 = new ArrayList<DefinicionFlujo.TransicionDef>( list.size() );
        for ( DtosTramite.TransicionEntrada transicionEntrada : list ) {
            list1.add( transicionEntradaToTransicionDef( transicionEntrada ) );
        }

        return list1;
    }

    protected DefinicionFlujo.RequisitoDef requisitoEntradaToRequisitoDef(DtosTramite.RequisitoEntrada requisitoEntrada) {
        if ( requisitoEntrada == null ) {
            return null;
        }

        String codigo = null;
        String nombre = null;
        String descripcion = null;
        boolean obligatorio = false;
        Map<String, Object> condicion = null;
        String servicioVerificacion = null;

        codigo = requisitoEntrada.codigo();
        nombre = requisitoEntrada.nombre();
        descripcion = requisitoEntrada.descripcion();
        obligatorio = requisitoEntrada.obligatorio();
        Map<String, Object> map = requisitoEntrada.condicion();
        if ( map != null ) {
            condicion = new LinkedHashMap<String, Object>( map );
        }
        servicioVerificacion = requisitoEntrada.servicioVerificacion();

        DefinicionFlujo.RequisitoDef requisitoDef = new DefinicionFlujo.RequisitoDef( codigo, nombre, descripcion, obligatorio, condicion, servicioVerificacion );

        return requisitoDef;
    }

    protected List<DefinicionFlujo.RequisitoDef> requisitoEntradaListToRequisitoDefList(List<DtosTramite.RequisitoEntrada> list) {
        if ( list == null ) {
            return null;
        }

        List<DefinicionFlujo.RequisitoDef> list1 = new ArrayList<DefinicionFlujo.RequisitoDef>( list.size() );
        for ( DtosTramite.RequisitoEntrada requisitoEntrada : list ) {
            list1.add( requisitoEntradaToRequisitoDef( requisitoEntrada ) );
        }

        return list1;
    }
}
