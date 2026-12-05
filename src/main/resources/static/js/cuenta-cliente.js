// Cuenta del cliente en la web pública: Google o correo/contraseña (Firebase Authentication).
// Firebase confirma el correo y envía el enlace para restablecer la contraseña;
// el servidor verifica el token y abre la sesión del cliente.

import {
    iniciarFirebase, tokenConGoogle, tokenConCorreo, crearCuenta, enviarRestablecimiento, mensajeFirebase,
} from './firebase-cliente.js';

const $ = (id) => document.getElementById(id);
let cliente = null;
let modoRegistro = false;
let alCambiar = () => {};

async function pedir(metodo, ruta, cuerpo) {
    const opciones = { method: metodo, headers: { 'X-Requested-With': 'XMLHttpRequest' }, credentials: 'same-origin' };
    if (cuerpo !== undefined) {
        opciones.headers['Content-Type'] = 'application/json';
        opciones.body = JSON.stringify(cuerpo);
    }
    const r = await fetch('/api/cliente' + ruta, opciones);
    const datos = await r.json().catch(() => null);
    if (!r.ok) throw Object.assign(new Error(datos?.mensaje || 'Ocurrió un error.'), { estado: r.status });
    return datos;
}

/** Cliente conectado ({email, nombre, documento, telefono}) o null. */
export const clienteActual = () => cliente;

export async function iniciarCuentaCliente(cambio) {
    alCambiar = cambio || alCambiar;
    if (!(await iniciarFirebase().catch(() => false))) return; // sin Firebase configurado no hay cuentas
    $('btn-mi-cuenta').hidden = false;
    $('btn-mi-cuenta').addEventListener('click', abrir);
    $('cerrar-cuenta').addEventListener('click', () => $('dialogo-cuenta').close());
    $('cliente-google').addEventListener('click', () => ingresar(tokenConGoogle));
    $('form-cliente').addEventListener('submit', enviarFormulario);
    $('cliente-modo').addEventListener('click', () => cambiarModo(!modoRegistro));
    $('cliente-olvide').addEventListener('click', olvide);
    $('cliente-salir').addEventListener('click', salir);
    $('cuenta-reservar').addEventListener('click', () => $('dialogo-cuenta').close());
    try {
        establecer(await pedir('GET', '/sesion'));
    } catch {
        establecer(null);
    }
}

function establecer(datos) {
    cliente = datos;
    $('texto-mi-cuenta').textContent = cliente ? (cliente.nombre || 'Mi cuenta').split(' ')[0] : 'Mi cuenta';
    alCambiar(cliente);
}

async function abrir() {
    mensajes();
    if (cliente) {
        await mostrarPanel();
    } else {
        cambiarModo(false);
        $('cuenta-acceso').hidden = false;
        $('cuenta-panel').hidden = true;
    }
    $('dialogo-cuenta').showModal();
}

function mensajes(error = '', ok = '') {
    $('cliente-error').textContent = error;
    $('cliente-ok').textContent = ok;
}

function cambiarModo(registro) {
    modoRegistro = registro;
    $('campo-nombre-cliente').hidden = !registro;
    $('acceso-titulo').textContent = registro ? 'Crear cuenta' : 'Bienvenido';
    $('btn-cliente-enviar').textContent = registro ? 'Crear cuenta' : 'Ingresar';
    $('cliente-modo').textContent = registro ? '¿Ya tiene cuenta? Ingresar' : '¿No tiene cuenta? Crear una';
    $('form-cliente').contrasena.autocomplete = registro ? 'new-password' : 'current-password';
    mensajes();
}

async function ingresar(obtenerToken) {
    mensajes();
    try {
        const idToken = await obtenerToken();
        establecer(await pedir('POST', '/sesion', { idToken }));
        await mostrarPanel();
    } catch (e) {
        mensajes(e.code ? mensajeFirebase(e) : e.message);
    }
}

async function enviarFormulario(e) {
    e.preventDefault();
    const form = e.target;
    const email = form.email.value.trim();
    const contrasena = form.contrasena.value;
    if (!form.email.checkValidity() || contrasena.length < 6) {
        mensajes('Ingrese un correo válido y una contraseña de al menos 6 caracteres.');
        return;
    }
    if (!modoRegistro) {
        await ingresar(() => tokenConCorreo(email, contrasena));
        return;
    }
    if (!form.nombre.value.trim()) {
        mensajes('Ingrese su nombre completo.');
        return;
    }
    try {
        await crearCuenta(form.nombre.value.trim(), email, contrasena);
        form.contrasena.value = '';
        cambiarModo(false);
        mensajes('', 'Cuenta creada. Le enviamos un correo para confirmar su dirección; luego ingrese aquí.');
    } catch (err) {
        mensajes(mensajeFirebase(err));
    }
}

async function olvide() {
    const email = $('form-cliente').email.value.trim();
    if (!email || !$('form-cliente').email.checkValidity()) {
        mensajes('Escriba su correo arriba y vuelva a presionar «¿Olvidó su contraseña?».');
        $('form-cliente').email.focus();
        return;
    }
    try {
        await enviarRestablecimiento(email);
    } catch (err) {
        if (err.code !== 'auth/user-not-found') {
            mensajes(mensajeFirebase(err));
            return;
        }
    }
    mensajes('', 'Si el correo tiene una cuenta, recibirá un enlace para elegir una nueva contraseña.');
}

async function mostrarPanel() {
    $('cuenta-acceso').hidden = true;
    $('cuenta-panel').hidden = false;
    $('cuenta-nombre').textContent = 'Hola' + (cliente.nombre ? ', ' + cliente.nombre.split(' ')[0] : '');
    $('cuenta-email').textContent = cliente.email;
    $('panel-error').textContent = '';
    await cargarReservas();
}

async function cargarReservas() {
    const lista = $('mis-reservas');
    try {
        const reservas = await pedir('GET', '/reservas');
        if (!reservas.length) {
            lista.replaceChildren(nodo('p', 'vacio-cuenta', 'Aún no tiene reservas con este correo.'));
            return;
        }
        lista.replaceChildren(...reservas.map(itemReserva));
    } catch (e) {
        if (e.estado === 401) {
            establecer(null);
            await abrir();
            return;
        }
        $('panel-error').textContent = e.message;
    }
}

const fecha = (iso) => new Date(iso + 'T12:00:00').toLocaleDateString('es-PE', { day: 'numeric', month: 'short', year: 'numeric' });
const soles = (v) => 'S/ ' + Number(v ?? 0).toLocaleString('es-PE', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
const ESTADOS = { PENDIENTE: 'Pendiente de pago', CONFIRMADA: 'Confirmada', EN_CURSO: 'En curso', FINALIZADA: 'Finalizada', CANCELADA: 'Cancelada' };

function nodo(etiqueta, clase, ...hijos) {
    const n = document.createElement(etiqueta);
    if (clase) n.className = clase;
    for (const h of hijos) if (h != null) n.append(h instanceof Node ? h : document.createTextNode(String(h)));
    return n;
}

function itemReserva(r) {
    const item = nodo('div', 'reserva-item',
        nodo('div', null, nodo('b', null, 'Reserva #' + r.codigo + ' · ' + r.habitacion), nodo('br'),
            nodo('small', null, fecha(r.fechaIngreso) + ' → ' + fecha(r.fechaSalida))),
        nodo('div', 'monto', soles(r.total)),
        nodo('span', 'estado ' + r.estado, ESTADOS[r.estado] || r.estado));
    if (r.estado === 'PENDIENTE') {
        const cancelar = nodo('button', 'enlace-simple', 'Cancelar reserva');
        cancelar.type = 'button';
        cancelar.style.justifySelf = 'end';
        cancelar.addEventListener('click', async () => {
            if (!confirm('¿Cancelar la reserva #' + r.codigo + '?')) return;
            try {
                await pedir('POST', '/reservas/' + r.codigo + '/cancelar');
                await cargarReservas();
            } catch (e) {
                $('panel-error').textContent = e.message;
            }
        });
        item.append(cancelar);
    }
    return item;
}

async function salir() {
    await pedir('POST', '/salir').catch(() => {});
    establecer(null);
    $('dialogo-cuenta').close();
}
