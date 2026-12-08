/* eslint-disable react-refresh/only-export-components */
import { createContext, useState, useCallback, useEffect, useRef } from 'react';
import PropTypes from 'prop-types';
import { authService } from '../services/authService';
import { onSesionExpirada } from '../services/api';

export const SessionContext = createContext(null);

// Versiones anteriores guardaban aquí los datos del usuario; ya no se usa.
const CLAVE_LEGADA = 'sesion_usuario';

/**
 * La sesión vive en cookies HttpOnly que maneja el backend. Aquí solo se
 * guardan en memoria los datos del usuario, que se piden al cargar la página.
 */
export function SessionProvider({ children }) {
  const [sesion, setSesion] = useState(null);
  const [cargando, setCargando] = useState(true);
  const [sesionExpirada, setSesionExpirada] = useState(false);
  const sesionRef = useRef(null);

  const establecerSesion = useCallback((nueva) => {
    sesionRef.current = nueva;
    setSesion(nueva);
  }, []);

  useEffect(() => {
    localStorage.removeItem(CLAVE_LEGADA);
    const controller = new AbortController();
    authService
      .obtenerSesion({ signal: controller.signal })
      .then((response) => establecerSesion(response.data))
      .catch(() => {
        if (!controller.signal.aborted) establecerSesion(null);
      })
      .finally(() => {
        if (!controller.signal.aborted) setCargando(false);
      });
    return () => controller.abort();
  }, [establecerSesion]);

  // Solo se avisa "sesión expirada" si había una sesión abierta; al cargar la
  // página sin haber iniciado sesión simplemente se muestra el login.
  useEffect(
    () =>
      onSesionExpirada(() => {
        if (sesionRef.current) {
          setSesionExpirada(true);
        }
        establecerSesion(null);
      }),
    [establecerSesion]
  );

  const login = useCallback(async (correo, contrasena) => {
    const response = await authService.login(correo, contrasena);
    setSesionExpirada(false);
    establecerSesion(response.data);
    return response.data;
  }, [establecerSesion]);

  const logout = useCallback(async () => {
    try {
      await authService.logout();
    } catch {
      // Aunque falle la llamada, localmente la sesión se cierra igual.
    }
    setSesionExpirada(false);
    establecerSesion(null);
  }, [establecerSesion]);

  const updateSesion = useCallback((cambiosParciales) => {
    setSesion((actual) => {
      const actualizada = actual ? { ...actual, ...cambiosParciales } : actual;
      sesionRef.current = actualizada;
      return actualizada;
    });
  }, []);

  return (
    <SessionContext.Provider
      value={{ sesion, cargando, sesionExpirada, login, logout, updateSesion }}
    >
      {children}
    </SessionContext.Provider>
  );
}

SessionProvider.propTypes = {
  children: PropTypes.node,
};
