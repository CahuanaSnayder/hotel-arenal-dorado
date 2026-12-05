// Punto de entrada: navegación entre vistas y manejo de la sesión.

import { api, alExpirarSesion } from './api.js';
import { el, contenido, saludo } from './ui.js';
import { vistaCatalogo } from './catalogos.js';
import { vistaReservas, limpiarSeleccion } from './reservas.js';
import { vistaReportes } from './reportes.js';
import { vistaUsuarios } from './usuarios.js';
import { abrirCuenta } from './cuenta.js';
import { guardarSesion, cerrarSesionLocal } from './sesion.js';
import { iniciarFirebase, tokenConGoogle, mensajeFirebase } from '../../js/firebase-cliente.js';

const vistas = {
    reservas: vistaReservas,
    huespedes: () => vistaCatalogo('huespedes'),
    habitaciones: () => vistaCatalogo('habitaciones'),
    servicios: () => vistaCatalogo('servicios'),
    reportes: vistaReportes,
    usuarios: vistaUsuarios,
};

const formularios = ['form-login', 'form-codigo', 'form-olvide', 'form-restablecer', 'form-cambio-obligatorio',
    'form-dos-pasos-obligatorio'];
let tokenRestablecer = null;

async function irA(seccion) {
    document.querySelectorAll('#menu button').forEach(b =>
        b.classList.toggle('activo', b.dataset.seccion === seccion));
    try {
        await vistas[seccion]();
    } catch (e) {
        contenido().replaceChildren(el('div', { class: 'tarjeta' }, el('div', { class: 'vacio' }, e.message)));
    }
}

/** Muestra uno de los pasos del acceso (login, código 2FA, olvidé, nueva contraseña). */
function mostrarPaso(id) {
    for (const f of formularios) {
        const form = document.getElementById(f);
        form.hidden = f !== id;
        form.querySelectorAll('.error, .ok').forEach(p => { p.textContent = ''; });
    }
    document.getElementById('vista-app').hidden = true;
    document.getElementById('vista-login').hidden = false;
    document.querySelector('#' + id + ' input')?.focus();
}

const mostrarLogin = () => mostrarPaso('form-login');

function mostrarApp(sesion) {
    if (sesion.debeCambiarContrasena) {
        // El servidor no deja usar nada más hasta que la cambie.
        mostrarPaso('form-cambio-obligatorio');
        return;
    }
    if (sesion.debeConfigurarDosPasos) {
        prepararDosPasosObligatorio();
        return;
    }
    guardarSesion(sesion);
    const usuario = sesion.usuario;
    document.getElementById('nombre-usuario').textContent = usuario;
    document.getElementById('rol-usuario').textContent = sesion.rolDescripcion;
    document.getElementById('avatar-usuario').textContent = usuario.charAt(0) || '?';
    document.getElementById('saludo').textContent = saludo();
    document.getElementById('menu-usuarios').hidden = sesion.rol !== 'ADMIN';
    document.getElementById('vista-login').hidden = true;
    document.getElementById('vista-app').hidden = false;
    irA('reservas');
}

/** Tras la contraseña o Google: entra, o pide el código si la cuenta tiene 2FA. */
function continuar(respuesta) {
    if (respuesta.requiereCodigo) {
        mostrarPaso('form-codigo');
    } else {
        mostrarApp(respuesta);
    }
}

async function iniciarSesion(e) {
    e.preventDefault();
    const form = e.target;
    const error = document.getElementById('login-error');
    error.textContent = '';
    try {
        const r = await api.post('/auth/login', { usuario: form.usuario.value, contrasena: form.contrasena.value });
        form.contrasena.value = '';
        continuar(r);
    } catch (err) {
        error.textContent = err.message;
    }
}

async function iniciarConGoogle() {
    const error = document.getElementById('login-error');
    error.textContent = '';
    try {
        const idToken = await tokenConGoogle();
        continuar(await api.post('/auth/google', { idToken }));
    } catch (err) {
        error.textContent = err.code ? mensajeFirebase(err) : err.message;
    }
}

async function enviarCodigo(e) {
    e.preventDefault();
    const form = e.target;
    const error = document.getElementById('codigo-error');
    error.textContent = '';
    try {
        const sesion = await api.post('/auth/codigo', { codigo: form.codigo.value.replace(/\s/g, '') });
        form.codigo.value = '';
        mostrarApp(sesion);
    } catch (err) {
        error.textContent = err.message;
        form.codigo.select();
    }
}

async function solicitarEnlace(e) {
    e.preventDefault();
    const form = e.target;
    document.getElementById('olvide-error').textContent = '';
    try {
        const r = await api.post('/auth/olvide', { usuario: form.usuario.value });
        document.getElementById('olvide-mensaje').textContent = r.mensaje;
    } catch (err) {
        document.getElementById('olvide-error').textContent = err.message;
    }
}

async function guardarNuevaContrasena(e) {
    e.preventDefault();
    const form = e.target;
    const error = document.getElementById('restablecer-error');
    if (form.contrasena.value !== form.repetir.value) {
        error.textContent = 'Las contraseñas no coinciden.';
        return;
    }
    try {
        const r = await api.post('/auth/restablecer', { token: tokenRestablecer, contrasena: form.contrasena.value });
        form.reset();
        tokenRestablecer = null;
        mostrarLogin();
        document.getElementById('login-error').textContent = '';
        alert(r.mensaje);
    } catch (err) {
        error.textContent = err.message;
    }
}

async function cambiarObligatorio(e) {
    e.preventDefault();
    const form = e.target;
    const error = document.getElementById('cambio-error');
    error.textContent = '';
    if (form.nueva.value !== form.repetir.value) {
        error.textContent = 'Las contraseñas nuevas no coinciden.';
        return;
    }
    try {
        await api.post('/cuenta/contrasena', { actual: form.actual.value, nueva: form.nueva.value });
        form.reset();
        mostrarApp(await api.get('/auth/sesion'));
    } catch (err) {
        error.textContent = err.message;
    }
}

async function prepararDosPasosObligatorio() {
    mostrarPaso('form-dos-pasos-obligatorio');
    const error = document.getElementById('obligatorio-error');
    try {
        const c = await api.post('/cuenta/dos-pasos/preparar');
        document.getElementById('obligatorio-qr').src = c.qr;
        document.getElementById('obligatorio-secreto').textContent = c.secreto.match(/.{1,4}/g).join(' ');
    } catch (err) {
        error.textContent = err.message;
    }
}

async function activarDosPasosObligatorio(e) {
    e.preventDefault();
    const form = e.target;
    const error = document.getElementById('obligatorio-error');
    error.textContent = '';
    try {
        await api.post('/cuenta/dos-pasos/activar', { codigo: form.codigo.value.replace(/\s/g, '') });
        form.reset();
        mostrarApp(await api.get('/auth/sesion'));
    } catch (err) {
        error.textContent = err.message;
        form.codigo.select();
    }
}

async function cerrarSesion() {
    await api.post('/auth/logout').catch(() => {});
    limpiarSeleccion();
    cerrarSesionLocal();
    mostrarLogin();
}

alExpirarSesion(mostrarLogin);
document.getElementById('form-login').addEventListener('submit', iniciarSesion);
document.getElementById('form-codigo').addEventListener('submit', enviarCodigo);
document.getElementById('form-olvide').addEventListener('submit', solicitarEnlace);
document.getElementById('form-restablecer').addEventListener('submit', guardarNuevaContrasena);
document.getElementById('btn-olvide').addEventListener('click', () => mostrarPaso('form-olvide'));
document.getElementById('btn-google').addEventListener('click', iniciarConGoogle);
document.querySelectorAll('[data-volver]').forEach(b => b.addEventListener('click', mostrarLogin));
document.getElementById('btn-salir').addEventListener('click', cerrarSesion);
document.getElementById('form-cambio-obligatorio').addEventListener('submit', cambiarObligatorio);
document.getElementById('btn-cambio-salir').addEventListener('click', cerrarSesion);
document.getElementById('form-dos-pasos-obligatorio').addEventListener('submit', activarDosPasosObligatorio);
document.getElementById('btn-dos-pasos-salir').addEventListener('click', cerrarSesion);
document.getElementById('btn-cuenta').addEventListener('click', abrirCuenta);
document.getElementById('menu').addEventListener('click', (e) => {
    const seccion = e.target.closest('button')?.dataset.seccion;
    if (seccion) irA(seccion);
});

// "Continuar con Google" solo aparece si Firebase está configurado en el servidor.
iniciarFirebase()
    .then(listo => { document.getElementById('google-bloque').hidden = !listo; })
    .catch(() => {});

// Enlace del correo: /admin/#restablecer=<token>. Se quita de la barra de direcciones al leerlo.
const enlace = location.hash.match(/^#restablecer=([A-Za-z0-9_-]+)$/);
if (enlace) {
    tokenRestablecer = enlace[1];
    history.replaceState(null, '', location.pathname);
    mostrarPaso('form-restablecer');
} else {
    // Al cargar: si ya hay sesión, entra directo.
    api.get('/auth/sesion')
        .then(mostrarApp)
        .catch(() => mostrarLogin());
}
