// "Mi cuenta": cambiar contraseña y activar/desactivar la verificación en dos pasos (TOTP).

import { api } from './api.js';
import { el, aviso } from './ui.js';

const $ = (id) => document.getElementById(id);

export async function abrirCuenta() {
    await refrescar();
    $('dialogo-cuenta').showModal();
}

async function refrescar() {
    const c = await api.get('/cuenta');
    $('cuenta-datos').textContent = c.usuario + ' · ' + c.rolDescripcion
        + (c.email ? ' · ' + c.email : ' · sin correo (pídele al administrador que lo registre para recuperar la contraseña)');
    $('dos-pasos-config').hidden = true;
    $('dos-pasos-error').textContent = '';
    const estado = $('dos-pasos-estado');
    const acciones = $('dos-pasos-acciones');
    if (c.dosPasos && c.dosPasosObligatorio) {
        estado.replaceChildren(el('span', { class: 'estado-ok' }, '✔ Activada (obligatoria).'),
            ' Si cambias de celular, pide al administrador que la reinicie desde Usuarios.');
        acciones.replaceChildren();
    } else if (c.dosPasos) {
        estado.replaceChildren(el('span', { class: 'estado-ok' }, '✔ Activada.'),
            ' Al ingresar se pide la contraseña y el código de tu app autenticadora.');
        acciones.replaceChildren(el('button', { class: 'btn peligro', onclick: desactivar }, 'Desactivar'));
    } else {
        estado.textContent = 'Desactivada. Actívala para que nadie pueda entrar solo con tu contraseña.';
        acciones.replaceChildren(el('button', { class: 'btn dorado', onclick: preparar }, 'Activar verificación en dos pasos'));
    }
}

async function preparar() {
    try {
        const c = await api.post('/cuenta/dos-pasos/preparar');
        $('dos-pasos-qr').src = c.qr;
        $('dos-pasos-secreto').textContent = c.secreto.match(/.{1,4}/g).join(' ');
        $('dos-pasos-acciones').replaceChildren();
        $('dos-pasos-config').hidden = false;
        $('form-activar-2fa').codigo.focus();
    } catch (e) {
        $('dos-pasos-error').textContent = e.message;
    }
}

async function activar(e) {
    e.preventDefault();
    const form = e.target;
    try {
        const r = await api.post('/cuenta/dos-pasos/activar', { codigo: form.codigo.value.replace(/\s/g, '') });
        form.reset();
        aviso(r.mensaje);
        await refrescar();
    } catch (err) {
        $('dos-pasos-error').textContent = err.message;
    }
}

async function desactivar() {
    const contrasena = prompt('Para desactivar la verificación en dos pasos, escribe tu contraseña:');
    if (!contrasena) return;
    try {
        const r = await api.post('/cuenta/dos-pasos/desactivar', { contrasena });
        aviso(r.mensaje);
        await refrescar();
    } catch (err) {
        $('dos-pasos-error').textContent = err.message;
    }
}

async function cambiarClave(e) {
    e.preventDefault();
    const form = e.target;
    $('clave-error').textContent = '';
    try {
        const r = await api.post('/cuenta/contrasena', { actual: form.actual.value, nueva: form.nueva.value });
        form.reset();
        aviso(r.mensaje);
    } catch (err) {
        $('clave-error').textContent = err.message;
    }
}

$('form-activar-2fa').addEventListener('submit', activar);
$('form-cambiar-clave').addEventListener('submit', cambiarClave);
$('cuenta-cerrar').addEventListener('click', () => $('dialogo-cuenta').close());
