package com.uisrael.inventario.infraestructura.repositorios;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.uisrael.inventario.infraestructura.persistencia.jpa.SesionTokenEntity;

public interface ISesionTokenJpaRepositorio extends JpaRepository<SesionTokenEntity, Long> {

	Optional<SesionTokenEntity> findByHashSesion(String hashSesion);

	Optional<SesionTokenEntity> findByHashRenovacion(String hashRenovacion);

	Optional<SesionTokenEntity> findFirstByHashRenovacionAnterior(String hashRenovacionAnterior);

	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("update SesionTokenEntity s set s.revocada = true "
			+ "where s.usuarioTi.idUsuarioTi = :idUsuarioTi and s.revocada = false")
	int revocarTodasDeUsuario(@Param("idUsuarioTi") int idUsuarioTi);

	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("update SesionTokenEntity s set s.revocada = true "
			+ "where s.usuarioTi.idUsuarioTi = :idUsuarioTi and s.revocada = false and s.idSesion <> :idSesion")
	int revocarOtrasDeUsuario(@Param("idUsuarioTi") int idUsuarioTi, @Param("idSesion") long idSesion);

	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("delete from SesionTokenEntity s where s.expiraRenovacion < :limite")
	int eliminarVencidasAntesDe(@Param("limite") LocalDateTime limite);

}
