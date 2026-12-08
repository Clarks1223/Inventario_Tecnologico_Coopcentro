package com.uisrael.inventario.aplicacion.casosuso.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.uisrael.inventario.dominio.documentos.ActasArchivadas;
import com.uisrael.inventario.dominio.documentos.IActaPdfGenerador;
import com.uisrael.inventario.dominio.entidades.ActaEntregaRecepcion;
import com.uisrael.inventario.dominio.entidades.Activo;
import com.uisrael.inventario.dominio.entidades.ActivoDetalle;
import com.uisrael.inventario.dominio.entidades.Cargo;
import com.uisrael.inventario.dominio.entidades.Empleado;
import com.uisrael.inventario.dominio.entidades.Oficina;
import com.uisrael.inventario.dominio.entidades.UsuarioTi;
import com.uisrael.inventario.dominio.repositorios.IActaEntregaRecepcionRepositorio;
import com.uisrael.inventario.dominio.repositorios.IActivoDetalleRepositorio;
import com.uisrael.inventario.dominio.repositorios.IActivoRepositorio;
import com.uisrael.inventario.dominio.repositorios.ICargoRepositorio;
import com.uisrael.inventario.dominio.repositorios.IEmpleadoRepositorio;
import com.uisrael.inventario.dominio.repositorios.IOficinaRepositorio;
import com.uisrael.inventario.dominio.repositorios.IUsuarioTiRepositorio;

/**
 * Devolver todo debe emitir una hoja por PC / movil, y los perifericos que no
 * caben en la hoja de una PC se agrupan en hojas extra en vez de salir uno por
 * hoja. Ningun periferico puede aparecer en dos hojas.
 */
class ArchivarLoteActasTest {

	private static final int ID_EMPLEADO = 7;
	private static final int ID_EMPLEADO_TI = 50;
	private static final int ID_USUARIO_TI = 3;

	@TempDir
	Path carpeta;

	private final Map<Integer, ActaEntregaRecepcion> actas = new HashMap<>();
	private final Map<Integer, Activo> activos = new HashMap<>();
	private final Map<Integer, ActivoDetalle> detalles = new HashMap<>();
	/** Valores de cada PDF generado, en orden. */
	private final List<Map<String, String>> hojas = new ArrayList<>();
	private final List<Integer> lote = new ArrayList<>();
	private ActaDocumentoUseCaseImpl useCase;

	@BeforeEach
	void setUp() {
		IActaEntregaRecepcionRepositorio actaRepositorio = mock(IActaEntregaRecepcionRepositorio.class);
		IActivoRepositorio activoRepositorio = mock(IActivoRepositorio.class);
		IActivoDetalleRepositorio detalleRepositorio = mock(IActivoDetalleRepositorio.class);
		IEmpleadoRepositorio empleadoRepositorio = mock(IEmpleadoRepositorio.class);
		ICargoRepositorio cargoRepositorio = mock(ICargoRepositorio.class);
		IOficinaRepositorio oficinaRepositorio = mock(IOficinaRepositorio.class);
		IUsuarioTiRepositorio usuarioTiRepositorio = mock(IUsuarioTiRepositorio.class);
		IActaPdfGenerador pdfGenerador = mock(IActaPdfGenerador.class);

		when(actaRepositorio.buscarPorId(anyInt())).thenAnswer(inv -> Optional.ofNullable(actas.get((int) inv.getArgument(0))));
		when(activoRepositorio.buscarPorId(anyInt())).thenAnswer(inv -> Optional.ofNullable(activos.get((int) inv.getArgument(0))));
		when(detalleRepositorio.buscarPorId(anyInt())).thenAnswer(inv -> Optional.ofNullable(detalles.get((int) inv.getArgument(0))));
		when(empleadoRepositorio.buscarPorId(ID_EMPLEADO))
				.thenReturn(Optional.of(new Empleado(ID_EMPLEADO, "Ana", "Paz", "1700000001", null, "100", 1, 1, null, true)));
		when(empleadoRepositorio.buscarPorId(ID_EMPLEADO_TI))
				.thenReturn(Optional.of(new Empleado(ID_EMPLEADO_TI, "Tec", "Nico", "1700000002", null, null, 1, 1, null, true)));
		when(cargoRepositorio.buscarPorId(anyInt())).thenReturn(Optional.of(new Cargo(1, "Analista", true)));
		when(oficinaRepositorio.buscarPorId(anyInt())).thenReturn(Optional.of(new Oficina(1, "Matriz", null, true)));
		UsuarioTi usuarioTi = new UsuarioTi();
		usuarioTi.setIdUsuarioTi(ID_USUARIO_TI);
		usuarioTi.setIdEmpleado(ID_EMPLEADO_TI);
		when(usuarioTiRepositorio.buscarPorId(ID_USUARIO_TI)).thenReturn(Optional.of(usuarioTi));
		when(pdfGenerador.generar(anyString(), any(), any())).thenAnswer(inv -> {
			hojas.add(new HashMap<>(inv.<Map<String, String>>getArgument(1)));
			return new byte[0];
		});

		useCase = new ActaDocumentoUseCaseImpl(actaRepositorio, activoRepositorio, detalleRepositorio,
				empleadoRepositorio, cargoRepositorio, oficinaRepositorio, usuarioTiRepositorio, pdfGenerador,
				carpeta.toString());
	}

	private void devuelto(int idActivo, String tipoActivo, String tipoDispositivo) {
		Activo activo = new Activo();
		activo.setIdActivo(idActivo);
		activo.setTipoActivo(tipoActivo);
		activo.setMarca("M");
		activo.setModelo("X");
		activo.setSerial("SN-" + idActivo);
		activos.put(idActivo, activo);
		ActivoDetalle detalle = new ActivoDetalle();
		detalle.setIdActivo(idActivo);
		detalle.setTipoDispositivo(tipoDispositivo);
		detalles.put(idActivo, detalle);

		ActaEntregaRecepcion acta = ActaEntregaRecepcion.entregaAEmpleado(idActivo, ID_EMPLEADO, ID_USUARIO_TI, null);
		acta.setIdActa(1000 + idActivo);
		acta.cerrar("Devolucion");
		actas.put(acta.getIdActa(), acta);
		lote.add(acta.getIdActa());
	}

	/** Seriales de todos los perifericos impresos, en todas las hojas. */
	private List<String> serialesImpresos() {
		List<String> seriales = new ArrayList<>();
		for (Map<String, String> hoja : hojas) {
			hoja.forEach((campo, valor) -> {
				boolean esSeriePeriferico = campo.startsWith("Serie_") && !campo.equals("Serie_Equipo")
						|| campo.startsWith("SeriePeriferico_");
				if (esSeriePeriferico && valor != null && !valor.isEmpty()) {
					seriales.add(valor);
				}
			});
		}
		return seriales;
	}

	@Test
	void unaPcConDiezPerifericosSaleEnDosHojasSinDuplicar() {
		devuelto(1, "desktop", null);
		devuelto(2, "periferico", "teclado");
		devuelto(3, "periferico", "teclado");
		devuelto(4, "periferico", "mouse");
		devuelto(5, "periferico", "mouse");
		devuelto(6, "periferico", "monitor");
		devuelto(7, "periferico", "monitor");
		devuelto(8, "periferico", "diadema");
		devuelto(9, "periferico", "diadema");
		devuelto(10, "periferico", "webcam");
		devuelto(11, "periferico", "webcam");

		ActasArchivadas archivadas = useCase.archivarLote(lote);

		assertEquals(2, archivadas.rutas().size());
		List<String> seriales = serialesImpresos();
		assertEquals(10, seriales.size());
		assertEquals(10, seriales.stream().distinct().count());
		assertEquals("SN-1", hojas.get(0).get("Serie_Equipo"));
		assertEquals(null, hojas.get(1).get("Serie_Equipo"));
	}

	@Test
	void perifericosSinPcSeAgrupanEnUnaHoja() {
		devuelto(2, "periferico", "teclado");
		devuelto(3, "periferico", "mouse");
		devuelto(4, "periferico", "diadema");

		ActasArchivadas archivadas = useCase.archivarLote(lote);

		assertEquals(1, archivadas.rutas().size());
		assertEquals(List.of("SN-2", "SN-3", "SN-4"), serialesImpresos().stream().sorted().toList());
	}

	@Test
	void pcYMovilSalenEnUnaHojaCadaUno() {
		devuelto(1, "laptop", null);
		devuelto(2, "periferico", "mouse");
		devuelto(3, "dispositivo_movil", null);
		devuelto(4, "impresora_termica", null);

		ActasArchivadas archivadas = useCase.archivarLote(lote);

		assertEquals(2, archivadas.rutas().size());
	}
}
