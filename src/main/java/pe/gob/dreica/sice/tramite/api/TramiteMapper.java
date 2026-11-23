package pe.gob.dreica.sice.tramite.api;

import java.time.Instant;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import pe.gob.dreica.sice.documento.GestorDocumentos;
import pe.gob.dreica.sice.tramite.dominio.CargoElectronico;
import pe.gob.dreica.sice.tramite.dominio.DefinicionFlujo;
import pe.gob.dreica.sice.tramite.dominio.Estado;
import pe.gob.dreica.sice.tramite.dominio.Expediente;
import pe.gob.dreica.sice.tramite.dominio.Hito;
import pe.gob.dreica.sice.tramite.dominio.RequisitoDocumental;
import pe.gob.dreica.sice.tramite.dominio.TipoTramite;
import pe.gob.dreica.sice.tramite.dominio.Transicion;
import pe.gob.dreica.sice.tramite.api.DtosTramite.CargoDto;
import pe.gob.dreica.sice.tramite.api.DtosTramite.DefinicionDto;
import pe.gob.dreica.sice.tramite.api.DtosTramite.DocumentoDto;
import pe.gob.dreica.sice.tramite.api.DtosTramite.EstadoDto;
import pe.gob.dreica.sice.tramite.api.DtosTramite.ExpedienteFila;
import pe.gob.dreica.sice.tramite.api.DtosTramite.HitoDto;
import pe.gob.dreica.sice.tramite.api.DtosTramite.RequisitoDto;
import pe.gob.dreica.sice.tramite.api.DtosTramite.TipoTramiteDetalle;
import pe.gob.dreica.sice.tramite.api.DtosTramite.TipoTramiteResumen;
import pe.gob.dreica.sice.tramite.api.DtosTramite.TransicionDto;
import pe.gob.dreica.sice.tramite.api.DtosTramite.VersionDto;

@Mapper
interface TramiteMapper {

    @Mapping(target = "tipoTramite", source = "e.tipoTramite.nombre")
    @Mapping(target = "estado", source = "e.estado.nombre")
    @Mapping(target = "estadoCodigo", source = "e.estado.codigo")
    @Mapping(target = "vencido", expression = "java(e.vencido(ahora))")
    @Mapping(target = "cerrado", expression = "java(e.cerrado())")
    ExpedienteFila fila(Expediente e, Instant ahora);

    CargoDto cargo(CargoElectronico c);

    DocumentoDto documento(GestorDocumentos.DocumentoResumen d);

    VersionDto version(GestorDocumentos.VersionResumen v);

    TipoTramiteResumen resumen(TipoTramite t);

    TipoTramiteDetalle detalle(TipoTramite t);

    @Mapping(target = "inicial", source = "esInicial")
    @Mapping(target = "plazoCantidad", source = "plazo.cantidad")
    @Mapping(target = "plazoUnidad", source = "plazo.unidad")
    EstadoDto estado(Estado e);

    @Mapping(target = "accion", source = "codigoAccion")
    @Mapping(target = "origen", source = "origen.codigo")
    @Mapping(target = "destino", source = "destino.codigo")
    @Mapping(target = "permiso", source = "permisoRequerido")
    @Mapping(target = "hito", source = "hito.codigo")
    TransicionDto transicion(Transicion t);

    RequisitoDto requisito(RequisitoDocumental r);

    HitoDto hito(Hito h);

    DefinicionFlujo definicion(DefinicionDto dto);
}
