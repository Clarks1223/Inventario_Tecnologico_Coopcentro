package com.uisrael.inventario.infraestructura.persistencia.mapeadores;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.uisrael.inventario.dominio.entidades.SesionToken;
import com.uisrael.inventario.infraestructura.persistencia.jpa.SesionTokenEntity;

@Mapper(componentModel = "spring", uses = IReferenciaJpaMapper.class)
public interface ISesionTokenJpaMapper {

	@Mapping(source = "usuarioTi.idUsuarioTi", target = "idUsuarioTi")
	SesionToken toDomain(SesionTokenEntity entity);

	@Mapping(source = "idUsuarioTi", target = "usuarioTi")
	SesionTokenEntity toEntity(SesionToken sesion);

}
