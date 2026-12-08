import { Navigate, Outlet } from 'react-router-dom';
import { useSession } from '../../hooks/useSession';
import LoadingSpinner from './LoadingSpinner';

const RequireAuth = () => {
  const { sesion, cargando } = useSession();

  // Mientras se consulta la sesión al backend no se sabe si hay que ir al login.
  if (cargando) {
    return <LoadingSpinner message="Verificando sesión..." />;
  }

  if (!sesion) {
    return <Navigate to="/login" replace />;
  }

  return <Outlet />;
};

export default RequireAuth;
