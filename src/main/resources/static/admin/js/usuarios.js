// Cuentas del personal (solo ADMIN): crear, cambiar correo y rol, quitar 2FA y eliminar.

import { api } from './api.js';
import { el, accion, tabla, encabezado, contenido, abrirFormulario, aviso } from './ui.js';
import { usuarioActual } from './sesion.js';

async function editar(usuario, recargar) {
    const roles = (await api.get('/usuarios/roles')).map(r => ({ valor: r.valor, texto: r.texto }));
    const nuevo = !usuario;
    const campos = nuevo
        ? [
            { nombre: 'usuario', etiqueta: 'Usuario (3–50: letras, números, . _ -)' },
            { nombre: 'email', etiqueta: 'Correo (para recuperar la contraseña y entrar con Google)', tipo: 'email', requerido: false },
            { nombre: 'rol', etiqueta: 'Rol', tipo: 'select', opciones: roles },
            { nombre: 'contrasena', etiqueta: 'Contraseña inicial (8+ caracteres, letras y números)', tipo: 'password' },
        ]
        : [
            { nombre: 'email', etiqueta: 'Correo (para recuperar la contraseña y entrar con Google)', tipo: 'email', requerido: false },
            { nombre: 'rol', etiqueta: 'Rol', tipo: 'select', opciones: roles },
        ];
    abrirFormulario(nuevo ? 'Nuevo usuario del personal' : 'Editar ' + usuario.usuario, campos, usuario, async (valores) => {
        const r = nuevo
            ? await api.post('/usuarios', valores)
            : await api.put('/usuarios/' + usuario.idUsuario, valores);
        aviso(r.mensaje);
        await recargar();
    });
}

export async function vistaUsuarios() {
    const recargar = () => vistaUsuarios();
    const usuarios = await api.get('/usuarios');
    const yo = usuarioActual()?.usuario;

    const columnas = [
        { titulo: 'Usuario', valor: u => u.usuario },
        { titulo: 'Correo', valor: u => u.email || '—' },
        { titulo: 'Rol', valor: u => u.rolDescripcion },
        { titulo: 'Contraseña', valor: u => el('span', { class: 'insignia' + (u.debeCambiarContrasena ? '' : ' si') },
            u.debeCambiarContrasena ? 'Debe cambiarla' : 'Cambiada') },
        { titulo: '2 pasos', valor: u => el('span', { class: 'insignia' + (u.dosPasos ? ' si' : '') }, u.dosPasos ? 'Activa' : 'No') },
        {
            titulo: 'Acciones', acciones: true, valor: u => [
                el('button', { class: 'btn chico', onclick: () => editar(u, recargar) }, 'Editar'),
                u.dosPasos ? el('button', {
                    class: 'btn chico', title: 'Para quien perdió su celular',
                    onclick: () => confirm('¿Quitar la verificación en dos pasos de ' + u.usuario + '?')
                        && accion(api.post('/usuarios/' + u.idUsuario + '/quitar-dos-pasos'), recargar),
                }, 'Quitar 2FA') : null,
                u.usuario !== yo ? el('button', {
                    class: 'btn chico peligro',
                    onclick: () => confirm('¿Eliminar la cuenta ' + u.usuario + '?')
                        && accion(api.eliminar('/usuarios/' + u.idUsuario), recargar),
                }, 'Eliminar') : null,
            ],
        },
    ];

    contenido().replaceChildren(
        encabezado('Usuarios del personal',
            el('button', { class: 'btn primario', onclick: () => editar(null, recargar) }, '+ Nuevo usuario'),
            usuarios.length + ' cuentas · El correo permite recuperar la contraseña y entrar con Google.'),
        el('div', { class: 'tarjeta' }, tabla(columnas, usuarios))
    );
}
