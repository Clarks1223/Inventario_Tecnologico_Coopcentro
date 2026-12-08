import api from './api';

// Los tokens de sesión viajan solo en cookies HttpOnly que fija el backend:
// el frontend nunca los ve ni los guarda.
export const authService = {
  login: async (correo, contrasena) => {
    return await api.post('auth/login', { correo, contrasena });
  },
  obtenerSesion: async (config = {}) => {
    return await api.get('auth/sesion', config);
  },
  logout: async () => {
    return await api.post('auth/logout');
  },
  solicitarRecuperacion: async (correo) => {
    return await api.post('auth/solicitar-recuperacion', { correo });
  },
  restablecerContrasena: async (data) => {
    return await api.post('auth/restablecer-contrasena', data);
  },
};
