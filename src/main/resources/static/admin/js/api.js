// Cliente de la API REST. No conoce la interfaz: si la sesión expira, avisa
// a quien se haya suscrito con alExpirarSesion().

let manejadorSesionExpirada = () => {};

/** Registra qué hacer cuando el servidor responde 401 (sesión vencida). */
export function alExpirarSesion(manejador) {
    manejadorSesionExpirada = manejador;
}

async function pedir(metodo, ruta, cuerpo) {
    // X-Requested-With: el servidor rechaza las peticiones que modifican datos sin esta cabecera (CSRF).
    const opciones = { method: metodo, headers: { 'X-Requested-With': 'XMLHttpRequest' }, credentials: 'same-origin' };
    if (cuerpo !== undefined) {
        opciones.headers['Content-Type'] = 'application/json';
        opciones.body = JSON.stringify(cuerpo);
    }
    let respuesta;
    try {
        respuesta = await fetch('/api' + ruta, opciones);
    } catch {
        throw new Error('No se pudo conectar con el servidor.');
    }
    const datos = await respuesta.json().catch(() => null);
    if (respuesta.status === 401 && !ruta.startsWith('/auth')) {
        manejadorSesionExpirada();
    }
    if (!respuesta.ok) {
        throw new Error(datos?.mensaje || 'Error ' + respuesta.status);
    }
    return datos;
}

export const api = {
    get: (ruta) => pedir('GET', ruta),
    post: (ruta, cuerpo) => pedir('POST', ruta, cuerpo ?? {}),
    put: (ruta, cuerpo) => pedir('PUT', ruta, cuerpo),
    eliminar: (ruta) => pedir('DELETE', ruta),
};
