// Web pública del Hotel Arenal Dorado: catálogo, disponibilidad y reserva en línea.
// Todo el texto que viene del servidor se inserta con textContent (sin riesgo de XSS).

import { iniciarCuentaCliente, clienteActual } from './cuenta-cliente.js';

// ---------- Cliente de la API pública ----------

async function pedir(metodo, ruta, cuerpo) {
    const opciones = { method: metodo, headers: { 'X-Requested-With': 'XMLHttpRequest' } };
    if (cuerpo !== undefined) {
        opciones.headers['Content-Type'] = 'application/json';
        opciones.body = JSON.stringify(cuerpo);
    }
    let respuesta;
    try {
        respuesta = await fetch('/api/publico' + ruta, opciones);
    } catch {
        throw new Error('No se pudo conectar con el hotel. Revise su conexión.');
    }
    const datos = await respuesta.json().catch(() => null);
    if (!respuesta.ok) throw new Error(datos?.mensaje || 'Ocurrió un error. Intente de nuevo.');
    return datos;
}

const api = {
    get: (ruta) => pedir('GET', ruta),
    post: (ruta, cuerpo) => pedir('POST', ruta, cuerpo),
};

// ---------- Utilidades ----------

function el(etiqueta, clase, ...hijos) {
    const nodo = document.createElement(etiqueta);
    if (clase) nodo.className = clase;
    for (const hijo of hijos.flat()) {
        if (hijo === null || hijo === undefined || hijo === false) continue;
        nodo.append(hijo instanceof Node ? hijo : document.createTextNode(String(hijo)));
    }
    return nodo;
}

const soles = (v) => 'S/ ' + Number(v ?? 0).toLocaleString('es-PE', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
const fechaLarga = (iso) => new Date(iso + 'T12:00:00').toLocaleDateString('es-PE', { day: 'numeric', month: 'short', year: 'numeric' });
const isoLocal = (d) => new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
const sumarDias = (iso, dias) => {
    const d = new Date(iso + 'T12:00:00');
    d.setDate(d.getDate() + dias);
    return isoLocal(d);
};

const TIPOS = {
    SIMPLE: {
        nombre: 'Simple',
        descripcion: 'Un refugio sereno para el viajero que llega solo.',
        extras: ['Cama de 1½ plazas', 'Escritorio', 'Wi-Fi'],
    },
    DOBLE: {
        nombre: 'Doble',
        descripcion: 'Amplitud y descanso para compartir el viaje.',
        extras: ['Dos camas', 'TV cable', 'Wi-Fi'],
    },
    MATRIMONIAL: {
        nombre: 'Matrimonial',
        descripcion: 'Pensada para dos, con balcón hacia el atardecer.',
        extras: ['Cama King', 'Balcón', 'Frigobar'],
    },
    SUITE: {
        nombre: 'Suite',
        descripcion: 'Nuestro espacio más exclusivo, frente a las dunas.',
        extras: ['Sala privada', 'Jacuzzi', 'Vista a las dunas'],
    },
};
const tipoInfo = (tipo) => TIPOS[tipo] || { nombre: tipo, descripcion: '', extras: ['Wi-Fi'] };

const TEMPORADAS = { BAJA: 'Temporada baja · −15 %', REGULAR: 'Temporada regular', ALTA: 'Temporada alta · +25 %' };
const dosDigitos = (n) => String(n).padStart(2, '0');

// ---------- Navegación y efectos ----------

function iniciarNavegacion() {
    const nav = document.getElementById('nav');
    const links = document.getElementById('nav-links');
    const boton = document.getElementById('nav-menu');
    // El menú toma fondo apenas la página deja de estar arriba del todo. Se revisa en cada
    // evento que puede mover la página (scroll, carga, regreso con "atrás", cambio de tamaño
    // o de ancla), porque el navegador a veces restaura la posición sin avisar.
    const actualizar = () => nav.classList.toggle('solida', window.scrollY > 40);
    for (const evento of ['scroll', 'resize', 'load', 'pageshow', 'hashchange']) {
        window.addEventListener(evento, actualizar, { passive: true });
    }
    actualizar();
    requestAnimationFrame(actualizar);
    // Respaldo para navegadores sin "overflow: clip": la portada nunca debe quedar desplazada por dentro
    const portada = document.querySelector('.portada');
    portada?.addEventListener('scroll', () => { portada.scrollTop = 0; }, { passive: true });

    boton.addEventListener('click', () => {
        const abierto = links.classList.toggle('abierto');
        boton.setAttribute('aria-expanded', String(abierto));
    });
    links.addEventListener('click', (e) => {
        if (e.target.closest('a')) {
            links.classList.remove('abierto');
            boton.setAttribute('aria-expanded', 'false');
        }
    });
}

/** Las secciones aparecen suavemente al entrar en pantalla. */
const observador = 'IntersectionObserver' in window
    ? new IntersectionObserver((entradas) => {
        for (const entrada of entradas) {
            if (entrada.isIntersecting) {
                entrada.target.classList.add('visible');
                observador.unobserve(entrada.target);
            }
        }
    }, { threshold: 0.12 })
    : null;

function animarAlAparecer(...nodos) {
    for (const nodo of nodos) {
        nodo.classList.add('aparecer');
        if (observador) observador.observe(nodo); else nodo.classList.add('visible');
    }
}

// ---------- Catálogo ----------

async function cargarHabitaciones() {
    const contenedor = document.getElementById('lista-habitaciones');
    try {
        const habitaciones = await api.get('/habitaciones');
        const porTipo = new Map();
        for (const h of habitaciones) {
            const g = porTipo.get(h.tipo) || { tipo: h.tipo, desde: Infinity, capacidad: 0, cantidad: 0 };
            g.desde = Math.min(g.desde, Number(h.precioNoche));
            g.capacidad = Math.max(g.capacidad, h.capacidad);
            g.cantidad++;
            porTipo.set(h.tipo, g);
        }
        const tarjetas = [...porTipo.values()].sort((a, b) => a.desde - b.desde).map(tarjetaTipo);
        contenedor.replaceChildren(...(tarjetas.length ? tarjetas : [el('p', 'cargando', 'Pronto publicaremos nuestras habitaciones.')]));
        animarAlAparecer(...tarjetas);
    } catch (e) {
        contenedor.replaceChildren(el('p', 'cargando', e.message));
    }
}

/** Fila editorial común para el catálogo y los resultados de disponibilidad. */
function fila(numero, info, detalle, precio, boton) {
    return el('article', 'fila',
        el('span', 'fila-num', dosDigitos(numero)),
        el('div', 'fila-titulo', el('h3', null, info.nombre), el('p', 'fila-detalle', detalle)),
        el('div', 'fila-cuerpo',
            info.descripcion ? el('p', 'fila-descripcion', info.descripcion) : null,
            el('ul', 'fila-extras', info.extras.map(x => el('li', null, x)))),
        el('div', 'fila-precio', ...precio, boton));
}

function tarjetaTipo(g, i) {
    const boton = el('button', 'btn enlace', 'Ver fechas');
    boton.type = 'button';
    boton.addEventListener('click', () => {
        const selector = document.querySelector('.buscador select[name=huespedes]');
        selector.value = String(Math.min(g.capacidad, 6));
        document.getElementById('reservar').scrollIntoView({ behavior: 'smooth', block: 'center' });
        document.querySelector('.buscador input[name=ingreso]').focus({ preventScroll: true });
    });
    const detalle = `Hasta ${g.capacidad} ${g.capacidad === 1 ? 'huésped' : 'huéspedes'} · `
        + `${g.cantidad} ${g.cantidad === 1 ? 'habitación' : 'habitaciones'}`;
    return fila(i + 1, tipoInfo(g.tipo), detalle,
        [el('small', null, 'Desde'), el('b', null, soles(g.desde)), el('small', null, 'por noche')], boton);
}

async function cargarServicios() {
    const contenedor = document.getElementById('lista-servicios');
    try {
        const servicios = await api.get('/servicios');
        const tarjetas = servicios.map((s, i) => el('div', 'servicio',
            el('span', 'servicio-num', dosDigitos(i + 1)),
            el('h3', null, s.nombre),
            el('p', null, 'Tarifa', el('b', null, soles(s.precio)))));
        contenedor.replaceChildren(...(tarjetas.length ? tarjetas : [el('p', 'cargando', 'Consulte nuestros servicios en recepción.')]));
        animarAlAparecer(...tarjetas);
    } catch (e) {
        contenedor.replaceChildren(el('p', 'cargando', e.message));
    }
}

// ---------- Disponibilidad ----------

let busquedaActual = null;

function iniciarBuscador() {
    const form = document.getElementById('reservar');
    const hoy = isoLocal(new Date());
    form.ingreso.min = hoy;
    form.ingreso.max = sumarDias(hoy, 365);
    form.ingreso.value = sumarDias(hoy, 7);
    form.salida.min = sumarDias(form.ingreso.value, 1);
    form.salida.value = sumarDias(hoy, 9);

    form.ingreso.addEventListener('change', () => {
        form.salida.min = sumarDias(form.ingreso.value, 1);
        if (form.salida.value <= form.ingreso.value) form.salida.value = sumarDias(form.ingreso.value, 2);
    });

    form.addEventListener('submit', async (e) => {
        e.preventDefault();
        const error = document.getElementById('buscador-error');
        error.textContent = '';
        if (!form.ingreso.value || !form.salida.value) {
            error.textContent = 'Elija las fechas de llegada y salida.';
            return;
        }
        if (form.salida.value <= form.ingreso.value) {
            error.textContent = 'La salida debe ser posterior a la llegada.';
            return;
        }
        busquedaActual = { ingreso: form.ingreso.value, salida: form.salida.value, huespedes: Number(form.huespedes.value) };
        const boton = form.querySelector('button');
        boton.disabled = true;
        boton.textContent = 'Buscando…';
        try {
            await buscar();
            document.getElementById('resultados').scrollIntoView({ behavior: 'smooth' });
        } catch (err) {
            error.textContent = err.message;
        } finally {
            boton.disabled = false;
            boton.textContent = 'Consultar disponibilidad';
        }
    });
}

async function buscar() {
    const b = busquedaActual;
    const params = new URLSearchParams({ ingreso: b.ingreso, salida: b.salida, huespedes: b.huespedes });
    const d = await api.get('/disponibilidad?' + params);
    const seccion = document.getElementById('resultados');
    const lista = document.getElementById('lista-resultados');
    seccion.hidden = false;

    document.getElementById('resultados-titulo').textContent = d.opciones.length
        ? d.opciones.length + (d.opciones.length === 1 ? ' habitación disponible' : ' habitaciones disponibles')
        : 'Sin disponibilidad para esas fechas';
    const detalle = document.getElementById('resultados-detalle');
    detalle.replaceChildren(
        el('span', null, `${fechaLarga(b.ingreso)} — ${fechaLarga(b.salida)} · ${d.noches} ${d.noches === 1 ? 'noche' : 'noches'} · `
            + `${b.huespedes} ${b.huespedes === 1 ? 'huésped' : 'huéspedes'}`),
        el('span', 'temporada-pastilla', TEMPORADAS[d.temporada] || d.temporada));

    const tarjetas = d.opciones.map((o, i) => tarjetaOpcion(o, d, i));
    lista.replaceChildren(...(tarjetas.length ? tarjetas
        : [el('div', 'sin-resultados', 'No quedan habitaciones para esas fechas y huéspedes. Le sugerimos probar otras fechas.')]));
}

function tarjetaOpcion(opcion, disponibilidad, i) {
    const h = opcion.habitacion;
    const boton = el('button', 'btn oscuro', 'Reservar');
    boton.type = 'button';
    boton.addEventListener('click', () => abrirReserva(opcion, disponibilidad));
    const noches = `${disponibilidad.noches} ${disponibilidad.noches === 1 ? 'noche' : 'noches'}`;
    return fila(i + 1, tipoInfo(h.tipo),
        `Habitación ${h.numero} · Hasta ${h.capacidad} huéspedes · ${soles(h.precioNoche)} por noche`,
        [el('small', null, 'Total'), el('b', null, soles(opcion.total)), el('small', null, noches)], boton);
}

// ---------- Reserva ----------

let seleccion = null;

function abrirReserva(opcion, disponibilidad) {
    seleccion = { opcion, disponibilidad, ...busquedaActual };
    const h = opcion.habitacion;
    const form = document.getElementById('form-reserva');
    document.getElementById('paso-datos').hidden = false;
    document.getElementById('paso-exito').hidden = true;
    document.getElementById('reserva-error').textContent = '';
    document.getElementById('reserva-titulo').textContent = `${tipoInfo(h.tipo).nombre} · Hab. ${h.numero}`;

    const dato = (titulo, valor, clase) => el('div', clase, el('small', null, titulo), el('b', null, valor));
    document.getElementById('reserva-resumen').replaceChildren(
        dato('Llegada', fechaLarga(seleccion.ingreso)),
        dato('Salida', fechaLarga(seleccion.salida)),
        dato('Huéspedes', String(seleccion.huespedes)),
        dato(`Total · ${disponibilidad.noches} noches · ${TEMPORADAS[disponibilidad.temporada] || ''}`, soles(opcion.total), 'total'));

    form.sitioWeb.value = '';
    // Con la cuenta iniciada se completan los datos y el correo queda fijo (el servidor usa el verificado)
    const cliente = clienteActual();
    if (cliente) {
        form.nombre.value ||= cliente.nombre || '';
        form.documento.value ||= cliente.documento || '';
        form.telefono.value ||= cliente.telefono || '';
        form.email.value = cliente.email;
    }
    form.email.readOnly = Boolean(cliente);
    document.getElementById('dialogo-reserva').showModal();
    form.nombre.focus();
}

function iniciarReserva() {
    const dialogo = document.getElementById('dialogo-reserva');
    const form = document.getElementById('form-reserva');
    const cerrar = () => dialogo.close();
    document.getElementById('cerrar-reserva').addEventListener('click', cerrar);
    document.getElementById('btn-listo').addEventListener('click', cerrar);

    form.addEventListener('submit', async (e) => {
        e.preventDefault();
        const error = document.getElementById('reserva-error');
        error.textContent = '';
        if (!form.checkValidity()) {
            const invalido = form.querySelector(':invalid');
            error.textContent = mensajeCampo(invalido);
            invalido?.focus();
            return;
        }
        const boton = document.getElementById('btn-confirmar');
        boton.disabled = true;
        boton.textContent = 'Enviando…';
        try {
            const r = await api.post('/reservas', {
                idHabitacion: seleccion.opcion.habitacion.idHabitacion,
                fechaIngreso: seleccion.ingreso,
                fechaSalida: seleccion.salida,
                huespedes: seleccion.huespedes,
                nombre: form.nombre.value.trim(),
                documento: form.documento.value.trim(),
                email: form.email.value.trim(),
                telefono: form.telefono.value.trim(),
                sitioWeb: form.sitioWeb.value,
            });
            document.getElementById('reserva-codigo').textContent = '#' + r.codigo;
            document.getElementById('reserva-mensaje').textContent = r.mensaje + ' Total estimado: ' + soles(r.total) + '.';
            document.getElementById('paso-datos').hidden = true;
            document.getElementById('paso-exito').hidden = false;
            form.reset();
            buscar().catch(() => {});
        } catch (err) {
            error.textContent = err.message;
        } finally {
            boton.disabled = false;
            boton.textContent = 'Confirmar reserva';
        }
    });
}

function mensajeCampo(campo) {
    if (!campo) return 'Revise los datos ingresados.';
    switch (campo.name) {
        case 'nombre': return 'Ingrese su nombre completo.';
        case 'documento': return 'El documento debe tener entre 8 y 15 letras o números.';
        case 'email': return 'Ingrese un correo electrónico válido.';
        default: return 'Revise los datos ingresados.';
    }
}

// ---------- Inicio ----------

document.getElementById('anio').textContent = String(new Date().getFullYear());
iniciarNavegacion();
iniciarBuscador();
iniciarReserva();
animarAlAparecer(...document.querySelectorAll('.cabecera, .manifiesto, .cifras > div, .experiencia, .temporada, .contacto > *'));
cargarHabitaciones();
cargarServicios();
iniciarCuentaCliente();
