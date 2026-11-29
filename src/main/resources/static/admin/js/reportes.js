// Reportes (Factory Method en el backend): la vista solo pide el tipo de reporte.

import { api } from './api.js';
import { el, encabezado, contenido } from './ui.js';

async function generar(ruta, salida) {
    salida.textContent = 'Generando…';
    try {
        salida.textContent = (await api.get(ruta)).mensaje;
    } catch (e) {
        salida.textContent = 'No se pudo generar el reporte: ' + e.message;
    }
}

export async function vistaReportes() {
    const huespedes = await api.get('/huespedes');
    const salida = el('pre', { class: 'reporte' }, 'Seleccione un reporte para generarlo.');
    const selector = el('select', {},
        huespedes.map(h => el('option', { value: h.idHuesped }, h.nombre + ' (' + h.documento + ')')));

    contenido().replaceChildren(
        encabezado('Reportes', null, 'Generados con el patrón Factory Method.'),
        el('div', { class: 'tarjeta' }, el('div', { class: 'tarjeta-cuerpo' },
            el('div', { class: 'fila-form' },
                el('label', {}, 'Historial de huésped', selector),
                el('button', {
                    class: 'btn', disabled: !huespedes.length,
                    onclick: () => generar('/reportes/huesped/' + selector.value, salida),
                }, 'Generar reporte de huésped'),
                el('button', { class: 'btn primario', onclick: () => generar('/reportes/ocupacion', salida) },
                    'Reporte de ocupación general')))),
        el('div', { class: 'tarjeta' }, el('div', { class: 'tarjeta-cuerpo' }, salida))
    );
}
