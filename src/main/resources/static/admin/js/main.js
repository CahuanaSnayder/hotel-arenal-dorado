// Punto de entrada: navegación entre vistas y manejo de la sesión.

import { api, alExpirarSesion } from './api.js';
import { el, contenido, saludo } from './ui.js';
import { vistaCatalogo } from './catalogos.js';
import { vistaReservas, limpiarSeleccion } from './reservas.js';
import { vistaReportes } from './reportes.js';
import { guardarSesion, cerrarSesionLocal } from './sesion.js';

const vistas = {
    reservas: vistaReservas,
    huespedes: () => vistaCatalogo('huespedes'),
    habitaciones: () => vistaCatalogo('habitaciones'),
    servicios: () => vistaCatalogo('servicios'),
    reportes: vistaReportes,
};

async function irA(seccion) {
    document.querySelectorAll('#menu button').forEach(b =>
        b.classList.toggle('activo', b.dataset.seccion === seccion));
    try {
        await vistas[seccion]();
    } catch (e) {
        contenido().replaceChildren(el('div', { class: 'tarjeta' }, el('div', { class: 'vacio' }, e.message)));
    }
}

function mostrarLogin() {
    document.getElementById('vista-app').hidden = true;
    document.getElementById('vista-login').hidden = false;
    document.querySelector('#form-login input[name=usuario]').focus();
}

function mostrarApp(sesion) {
    guardarSesion(sesion);
    const usuario = sesion.usuario;
    document.getElementById('nombre-usuario').textContent = usuario;
    document.getElementById('rol-usuario').textContent = sesion.rolDescripcion;
    document.getElementById('avatar-usuario').textContent = usuario.charAt(0) || '?';
    document.getElementById('saludo').textContent = saludo();
    document.getElementById('vista-login').hidden = true;
    document.getElementById('vista-app').hidden = false;
    irA('reservas');
}

async function iniciarSesion(e) {
    e.preventDefault();
    const form = e.target;
    const error = document.getElementById('login-error');
    error.textContent = '';
    try {
        const sesion = await api.post('/auth/login', { usuario: form.usuario.value, contrasena: form.contrasena.value });
        form.contrasena.value = '';
        mostrarApp(sesion);
    } catch (err) {
        error.textContent = err.message;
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
document.getElementById('btn-salir').addEventListener('click', cerrarSesion);
document.getElementById('menu').addEventListener('click', (e) => {
    const seccion = e.target.closest('button')?.dataset.seccion;
    if (seccion) irA(seccion);
});

// Al cargar: si ya hay sesión, entra directo.
api.get('/auth/sesion')
    .then(mostrarApp)
    .catch(() => mostrarLogin());
