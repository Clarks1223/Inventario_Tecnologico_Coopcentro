import axios from 'axios';
import { keysToCamel, keysToSnake, trimStrings } from '../utils/caseConverter';

const api = axios.create({
  baseURL: import.meta.env.VITE_API_URL,
  headers: {
    'Content-Type': 'application/json',
  },
});

api.interceptors.request.use((config) => {
  if (config.data && !(config.data instanceof FormData)) {
    config.data = keysToCamel(trimStrings(config.data));
  }
  return config;
});

// Endpoints que no deben disparar una renovación al recibir 401: o son el
// propio login/renovación, o responden igual con o sin sesión.
const RUTAS_SIN_RENOVACION = [
  'auth/login',
  'auth/renovar',
  'auth/logout',
  'auth/solicitar-recuperacion',
  'auth/restablecer-contrasena',
];

const esRutaSinRenovacion = (url = '') =>
  RUTAS_SIN_RENOVACION.some((ruta) => url.replace(/^\/+/, '').startsWith(ruta));

const oyentesSesionExpirada = new Set();

/** Suscribe una función que se llama cuando la sesión venció y no se pudo renovar. */
export const onSesionExpirada = (oyente) => {
  oyentesSesionExpirada.add(oyente);
  return () => oyentesSesionExpirada.delete(oyente);
};

// Si varias peticiones reciben 401 a la vez, todas esperan una sola renovación:
// el backend rota el token de renovación y un segundo intento con el viejo fallaría.
let renovacionEnCurso = null;

const renovarSesion = () => {
  if (!renovacionEnCurso) {
    renovacionEnCurso = api.post('auth/renovar').finally(() => {
      renovacionEnCurso = null;
    });
  }
  return renovacionEnCurso;
};

/**
 * Ante un 401 intenta renovar la sesión una vez y repite la petición original.
 * Un 409 al renovar significa que otra pestaña ya lo hizo y el navegador ya
 * tiene las cookies nuevas, así que también se reintenta.
 */
const reintentarConSesionRenovada = async (error) => {
  const config = error.config;
  try {
    await renovarSesion();
  } catch (errorRenovacion) {
    if (errorRenovacion.response?.status !== 409) {
      oyentesSesionExpirada.forEach((oyente) => oyente());
      return Promise.reject(error);
    }
  }
  return api({ ...config, _reintentado: true });
};

api.interceptors.response.use(
  (response) => {
    if (response.data && response.config.responseType !== 'blob') {
      response.data = keysToSnake(response.data);
    }
    return response;
  },
  (error) => {
    if (axios.isCancel(error)) return Promise.reject(error);
    if (
      error.response?.status === 401 &&
      error.config &&
      !error.config._reintentado &&
      !esRutaSinRenovacion(error.config.url)
    ) {
      return reintentarConSesionRenovada(error);
    }
    if (error.response) {
      if (error.response.data && error.config?.responseType !== 'blob') {
        error.response.data = keysToSnake(error.response.data);
      }
      const { status } = error.response;
      if (status === 401) {
        console.error('Sesión no autorizada');
      } else if (status === 403) {
        console.error('Acceso denegado');
      } else if (status === 500) {
        console.error('Error interno del servidor');
      }
    } else if (error.request) {
      console.error('Error de red - sin respuesta del servidor');
    }
    return Promise.reject(error);
  }
);

export default api;
