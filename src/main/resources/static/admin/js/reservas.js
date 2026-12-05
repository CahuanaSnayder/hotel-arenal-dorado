// Reservas: ciclo de vida (patrón State en el backend) y consumos de servicios.

import { api } from './api.js';
import { el, soles, aviso, accion, tabla, encabezado, contenido, abrirFormulario, saludo, icono } from './ui.js';
import { puede } from './sesion.js';

/** Acciones permitidas según el estado de la reserva (refleja las clases Estado*). */
const accionesPorEstado = {
    PENDIENTE: ['confirmar', 'cancelar', 'eliminar'],
    CONFIRMADA: ['check-in', 'cancelar', 'consumos'],
    EN_CURSO: ['check-out', 'consumos'],
    FINALIZADA: ['consumos'],
    CANCELADA: ['eliminar'],
};

// ---------- Estado de la vista (encapsulado en este módulo) ----------

let reservaSeleccionada = null;

function seleccionar(id) {
    reservaSeleccionada = id;
    return vistaReservas();
}

/** Se llama al cerrar sesión para no mostrar la reserva del usuario anterior. */
export function limpiarSeleccion() {
    reservaSeleccionada = null;
}

// ---------- Datos ----------

async function cargarDatos() {
    const [reservas, huespedes, habitaciones, servicios, temporadas] = await Promise.all([
        api.get('/reservas'), api.get('/huespedes'), api.get('/habitaciones'),
        api.get('/servicios'), api.get('/reservas/temporadas'),
    ]);
    return { reservas, huespedes, habitaciones, servicios, temporadas };
}

// ---------- Nueva reserva ----------

function nuevaReserva({ huespedes, habitaciones, temporadas }) {
    if (!huespedes.length || !habitaciones.length) {
        aviso('Primero registre al menos un huésped y una habitación.', 'error');
        return;
    }
    const hoy = new Date().toISOString().slice(0, 10);
    abrirFormulario('Nueva reserva', [
        { nombre: 'idHuesped', etiqueta: 'Huésped', tipo: 'select',
          opciones: huespedes.map(h => ({ valor: h.idHuesped, texto: h.nombre + ' (' + h.documento + ')' })) },
        { nombre: 'idHabitacion', etiqueta: 'Habitación', tipo: 'select',
          opciones: habitaciones.map(h => ({
              valor: h.idHabitacion, texto: 'Hab. ' + h.numero + ' – ' + h.tipo + ' (' + soles(h.precioNoche) + ')',
          })) },
        { nombre: 'fechaIngreso', etiqueta: 'Fecha de ingreso', tipo: 'date' },
        { nombre: 'fechaSalida', etiqueta: 'Fecha de salida', tipo: 'date' },
        { nombre: 'temporada', etiqueta: 'Temporada', tipo: 'select', opciones: temporadas },
    ], { fechaIngreso: hoy, temporada: 'REGULAR' }, async (v) => {
        const r = await api.post('/reservas', {
            ...v, idHuesped: Number(v.idHuesped), idHabitacion: Number(v.idHabitacion),
        });
        aviso(r.mensaje);
        await vistaReservas();
    });
}

// ---------- Botones de acción según el estado ----------

function botonTransicion(id, ruta, texto) {
    return el('button', {
        class: 'btn chico', onclick: () => accion(api.post(`/reservas/${id}/${ruta}`), vistaReservas),
    }, texto);
}

function botonCancelar(id) {
    return el('button', {
        class: 'btn chico peligro',
        onclick: () => confirm('¿Cancelar la reserva #' + id + '?')
            && accion(api.post(`/reservas/${id}/cancelar`), vistaReservas),
    }, 'Cancelar');
}

function botonEliminar(id) {
    const alTerminar = () => {
        if (reservaSeleccionada === id) reservaSeleccionada = null;
        return vistaReservas();
    };
    return el('button', {
        class: 'btn chico peligro',
        onclick: () => confirm('¿Eliminar la reserva #' + id + '?')
            && accion(api.eliminar(`/reservas/${id}`), alTerminar),
    }, 'Eliminar');
}

const fabricaBotones = {
    'confirmar': id => botonTransicion(id, 'confirmar', 'Confirmar y cobrar'),
    'check-in': id => botonTransicion(id, 'check-in', 'Check-in'),
    'check-out': id => botonTransicion(id, 'check-out', 'Check-out'),
    'cancelar': botonCancelar,
    'eliminar': botonEliminar,
    'consumos': id => el('button', { class: 'btn chico', onclick: () => seleccionar(id) }, 'Consumos'),
};

/** Botones según el estado (patrón State) y el rol: sin permiso solo se pueden ver los consumos. */
function botonesDeAccion(reserva) {
    const acciones = accionesPorEstado[reserva.estado] || [];
    const permitidas = puede('RESERVAS') ? acciones : acciones.filter(a => a === 'consumos');
    return permitidas.map(a => fabricaBotones[a](reserva.idReserva));
}

// ---------- Tabla de reservas ----------

function columnasReservas({ huespedes, habitaciones }) {
    const nombreHuesped = id => huespedes.find(h => h.idHuesped === id)?.nombre ?? '#' + id;
    const numeroHabitacion = id => habitaciones.find(h => h.idHabitacion === id)?.numero ?? '#' + id;
    return [
        { titulo: '#', valor: r => r.idReserva },
        { titulo: 'Huésped', valor: r => nombreHuesped(r.idHuesped) },
        { titulo: 'Hab.', valor: r => numeroHabitacion(r.idHabitacion) },
        { titulo: 'Ingreso', valor: r => r.fechaIngreso },
        { titulo: 'Salida', valor: r => r.fechaSalida },
        { titulo: 'Temporada', valor: r => r.temporada },
        { titulo: 'Hospedaje', valor: r => soles(r.costoHospedaje), num: true },
        { titulo: 'Total', valor: r => soles(r.total), num: true },
        { titulo: 'Estado', valor: r => el('span', { class: 'estado ' + r.estado }, r.estado.replace('_', ' ')) },
        { titulo: 'Acciones', acciones: true, valor: botonesDeAccion },
    ];
}

// ---------- Panel de bienvenida e indicadores ----------

const ACTIVAS = ['PENDIENTE', 'CONFIRMADA', 'EN_CURSO'];

function bienvenida() {
    const fecha = new Date().toLocaleDateString('es-PE', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' });
    return el('div', { class: 'bienvenida' },
        el('h2', {}, saludo() + ', bienvenido al Arenal Dorado'),
        el('p', {}, fecha.charAt(0).toUpperCase() + fecha.slice(1) + ' · Resumen de la operación del hotel'));
}

function kpi(iconoSvg, valor, etiqueta, extra) {
    return el('div', { class: 'kpi' },
        el('div', { class: 'kpi-icono' }, iconoSvg),
        el('div', { class: 'kpi-texto' },
            el('div', { class: 'kpi-valor' }, valor),
            el('div', { class: 'kpi-etiqueta' }, etiqueta),
            extra));
}

function indicadores({ reservas, habitaciones }) {
    const activas = reservas.filter(r => ACTIVAS.includes(r.estado)).length;
    const enCurso = reservas.filter(r => r.estado === 'EN_CURSO');
    const ocupadas = new Set(enCurso.map(r => r.idHabitacion)).size;
    const ocupacion = habitaciones.length ? Math.round(ocupadas * 100 / habitaciones.length) : 0;
    const ingresos = reservas.filter(r => r.estado !== 'CANCELADA' && r.estado !== 'PENDIENTE')
        .reduce((suma, r) => suma + Number(r.total ?? 0), 0);

    return el('div', { class: 'kpis' },
        kpi(icono('M3 7h18v13H3z', 'M3 11h18', 'M8 3v6M16 3v6'), activas, 'Reservas activas'),
        kpi(icono('M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8z', 'M4 21c0-4 4-7 8-7s8 3 8 7'), enCurso.length, 'Huéspedes alojados'),
        kpi(icono('M3 18V8', 'M3 14h18v4', 'M21 18v-6a3 3 0 0 0-3-3h-7v5'), ocupacion + ' %',
            `Ocupación (${ocupadas} de ${habitaciones.length} hab.)`,
            el('div', { class: 'barra-ocupacion' }, el('span', { style: { width: ocupacion + '%' } }))),
        kpi(icono('M12 2v20', 'M17 6H9.5a3.5 3.5 0 0 0 0 7h5a3.5 3.5 0 0 1 0 7H6'), soles(ingresos), 'Ingresos confirmados'));
}

export async function vistaReservas() {
    const datos = await cargarDatos();
    const reserva = datos.reservas.find(r => r.idReserva === reservaSeleccionada);
    const panelConsumos = reserva ? await panelDeConsumos(reserva, datos.servicios) : null;

    contenido().replaceChildren(
        bienvenida(),
        indicadores(datos),
        encabezado('Reservas',
            puede('RESERVAS')
                ? el('button', { class: 'btn dorado', onclick: () => nuevaReserva(datos) }, '+ Nueva reserva')
                : el('span', { class: 'solo-lectura' }, 'Solo lectura para su rol'),
            'Ciclo de vida con el patrón State: pendiente → confirmada → en curso → finalizada.'),
        el('div', { class: 'tarjeta' },
            tabla(columnasReservas(datos), datos.reservas, 'Aún no hay reservas registradas.')),
        ...(panelConsumos ? [panelConsumos] : [])
    );
}

// ---------- Panel de consumos ----------

function columnasConsumos(servicios, editable) {
    const nombreServicio = id => servicios.find(s => s.idServicio === id)?.nombre ?? '#' + id;
    const columnas = [
        { titulo: 'Servicio', valor: c => nombreServicio(c.idServicio) },
        { titulo: 'Cantidad', valor: c => c.cantidad, num: true },
        { titulo: 'Subtotal', valor: c => soles(c.subtotal), num: true },
    ];
    if (editable) {
        columnas.push({
            titulo: '', acciones: true, valor: c => el('button', {
                class: 'btn chico peligro',
                onclick: () => accion(api.eliminar(`/consumos/${c.idConsumo}`), vistaReservas),
            }, 'Quitar'),
        });
    }
    return columnas;
}

function formularioConsumo(reserva, servicios) {
    const selector = el('select', { name: 'idServicio' },
        servicios.map(s => el('option', { value: s.idServicio }, s.nombre + ' – ' + soles(s.precio))));
    const cantidad = el('input', { name: 'cantidad', type: 'number', min: 1, value: 1, required: true });
    return el('form', {
        class: 'fila-form', onsubmit: (e) => {
            e.preventDefault();
            accion(api.post(`/reservas/${reserva.idReserva}/consumos`, {
                idServicio: Number(selector.value), cantidad: Number(cantidad.value),
            }), vistaReservas);
        },
    },
        el('label', {}, 'Servicio', selector),
        el('label', {}, 'Cantidad', cantidad),
        el('button', { type: 'submit', class: 'btn primario' }, 'Agregar'));
}

async function panelDeConsumos(reserva, servicios) {
    const consumos = await api.get(`/reservas/${reserva.idReserva}/consumos`);
    const editable = puede('CONSUMOS') && (reserva.estado === 'CONFIRMADA' || reserva.estado === 'EN_CURSO');

    return el('div', { class: 'tarjeta' },
        el('div', { class: 'tarjeta-cuerpo' },
            el('div', { class: 'encabezado' },
                el('h3', {}, `Consumos de la reserva #${reserva.idReserva} · Total ${soles(reserva.total)}`),
                el('button', { class: 'btn chico', onclick: () => seleccionar(null) }, 'Cerrar')),
            editable && servicios.length ? formularioConsumo(reserva, servicios) : null),
        tabla(columnasConsumos(servicios, editable), consumos, 'Sin consumos registrados.'));
}
