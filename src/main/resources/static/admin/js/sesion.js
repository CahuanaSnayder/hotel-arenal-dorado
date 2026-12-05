// Datos del usuario conectado. La interfaz los usa para ocultar lo que el rol no puede hacer;
// la verificación real la hace el servidor (SesionInterceptor + Permisos).

let actual = null;

export function guardarSesion(sesion) {
    actual = sesion;
}

export function cerrarSesionLocal() {
    actual = null;
}

export function usuarioActual() {
    return actual;
}

/** true si el rol puede modificar el módulo (HUESPEDES, HABITACIONES, SERVICIOS, RESERVAS, CONSUMOS). */
export function puede(modulo) {
    return Boolean(actual?.modificables?.includes(modulo));
}
