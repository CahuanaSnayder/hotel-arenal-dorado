// Catálogos (huéspedes, habitaciones, servicios): una sola vista genérica
// que se configura con la descripción de cada catálogo.

import { api } from './api.js';
import { el, soles, aviso, accion, tabla, encabezado, contenido, abrirFormulario } from './ui.js';
import { puede } from './sesion.js';

const catalogos = {
    huespedes: {
        modulo: 'HUESPEDES', titulo: 'Huéspedes', descripcion: 'Registro de clientes del hotel.', singular: 'huésped', nuevo: 'Nuevo', este: 'este', ruta: '/huespedes', id: 'idHuesped',
        campos: () => [
            { nombre: 'nombre', etiqueta: 'Nombre completo' },
            { nombre: 'documento', etiqueta: 'Documento (8–15 caracteres)' },
            { nombre: 'email', etiqueta: 'Correo', tipo: 'email' },
            { nombre: 'telefono', etiqueta: 'Teléfono', requerido: false },
        ],
        columnas: [
            { titulo: 'ID', valor: h => h.idHuesped },
            { titulo: 'Nombre', valor: h => h.nombre },
            { titulo: 'Documento', valor: h => h.documento },
            { titulo: 'Correo', valor: h => h.email },
            { titulo: 'Teléfono', valor: h => h.telefono },
        ],
    },
    habitaciones: {
        modulo: 'HABITACIONES', titulo: 'Habitaciones', descripcion: 'Inventario de habitaciones y tarifas por noche.', singular: 'habitación', nuevo: 'Nueva', este: 'esta', ruta: '/habitaciones', id: 'idHabitacion',
        campos: async () => [
            { nombre: 'numero', etiqueta: 'Número' },
            { nombre: 'tipo', etiqueta: 'Tipo', tipo: 'select', opciones: await api.get('/habitaciones/tipos') },
            { nombre: 'capacidad', etiqueta: 'Capacidad (personas)', tipo: 'number', min: 1 },
            { nombre: 'precioNoche', etiqueta: 'Precio por noche (S/)', tipo: 'number', paso: '0.01', min: 0 },
        ],
        columnas: [
            { titulo: 'ID', valor: h => h.idHabitacion },
            { titulo: 'Número', valor: h => h.numero },
            { titulo: 'Tipo', valor: h => h.tipo },
            { titulo: 'Capacidad', valor: h => h.capacidad, num: true },
            { titulo: 'Precio / noche', valor: h => soles(h.precioNoche), num: true },
        ],
    },
    servicios: {
        modulo: 'SERVICIOS', titulo: 'Servicios adicionales', descripcion: 'Spa, desayunos, tours y más para cobrar en la estadía.', singular: 'servicio', nuevo: 'Nuevo', este: 'este', ruta: '/servicios', id: 'idServicio',
        campos: () => [
            { nombre: 'nombre', etiqueta: 'Nombre' },
            { nombre: 'precio', etiqueta: 'Precio (S/)', tipo: 'number', paso: '0.01', min: 0 },
        ],
        columnas: [
            { titulo: 'ID', valor: s => s.idServicio },
            { titulo: 'Nombre', valor: s => s.nombre },
            { titulo: 'Precio', valor: s => soles(s.precio), num: true },
        ],
    },
};

/** Abre el formulario para registrar (registro = null) o editar un registro. */
async function editar(cfg, registro, recargar) {
    const campos = await cfg.campos();
    const nuevo = !registro;
    abrirFormulario((nuevo ? 'Registrar ' : 'Editar ') + cfg.singular, campos, registro, async (valores) => {
        const r = nuevo
            ? await api.post(cfg.ruta, valores)
            : await api.put(cfg.ruta + '/' + registro[cfg.id], valores);
        aviso(r.mensaje);
        await recargar();
    });
}

function eliminar(cfg, registro, recargar) {
    if (confirm('¿Eliminar ' + cfg.este + ' ' + cfg.singular + '?')) {
        accion(api.eliminar(cfg.ruta + '/' + registro[cfg.id]), recargar);
    }
}

export async function vistaCatalogo(clave) {
    const cfg = catalogos[clave];
    const recargar = () => vistaCatalogo(clave);
    const registros = await api.get(cfg.ruta);
    const editable = puede(cfg.modulo);

    const columnas = editable ? [...cfg.columnas, {
        titulo: 'Acciones', acciones: true, valor: r => [
            el('button', { class: 'btn chico', onclick: () => editar(cfg, r, recargar) }, 'Editar'),
            el('button', { class: 'btn chico peligro', onclick: () => eliminar(cfg, r, recargar) }, 'Eliminar'),
        ],
    }] : cfg.columnas;

    const boton = editable
        ? el('button', { class: 'btn primario', onclick: () => editar(cfg, null, recargar) },
            '+ ' + cfg.nuevo + ' ' + cfg.singular)
        : el('span', { class: 'solo-lectura' }, 'Solo lectura para su rol');

    contenido().replaceChildren(
        encabezado(cfg.titulo, boton, registros.length + ' registrados · ' + cfg.descripcion),
        el('div', { class: 'tarjeta' }, tabla(columnas, registros))
    );
}
