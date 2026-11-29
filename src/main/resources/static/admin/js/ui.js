// Utilidades de interfaz compartidas por todas las vistas.

/** Crea un elemento; los textos se asignan con textContent (sin inyección de HTML). */
export function el(etiqueta, atributos = {}, ...hijos) {
    const nodo = document.createElement(etiqueta);
    for (const [clave, valor] of Object.entries(atributos)) {
        if (valor === undefined || valor === null || valor === false) continue;
        if (clave === 'class') nodo.className = valor;
        else if (clave === 'style') Object.assign(nodo.style, valor); // CSSOM: permitido por la CSP
        else if (clave.startsWith('on')) nodo.addEventListener(clave.slice(2), valor);
        else nodo.setAttribute(clave, valor === true ? '' : valor);
    }
    for (const hijo of hijos.flat()) {
        if (hijo === null || hijo === undefined || hijo === false) continue;
        nodo.append(hijo instanceof Node ? hijo : document.createTextNode(String(hijo)));
    }
    return nodo;
}

export const soles = (valor) => 'S/ ' + Number(valor ?? 0)
    .toLocaleString('es-PE', { minimumFractionDigits: 2, maximumFractionDigits: 2 });

/** Área principal donde se dibuja cada vista. */
export const contenido = () => document.getElementById('contenido');

// ---------- Avisos (toast) ----------

let temporizadorToast;

export function aviso(mensaje, tipo = 'exito') {
    const toast = document.getElementById('toast');
    toast.textContent = mensaje;
    toast.className = 'toast visible ' + tipo;
    clearTimeout(temporizadorToast);
    temporizadorToast = setTimeout(() => toast.classList.remove('visible'), 3500);
}

/** Ejecuta una acción de la API mostrando su mensaje y refrescando la vista. */
export async function accion(promesa, alTerminar) {
    try {
        const r = await promesa;
        aviso(r?.mensaje || 'Operación realizada.');
        if (alTerminar) await alTerminar();
    } catch (e) {
        aviso(e.message, 'error');
    }
}

// ---------- Tablas ----------

/** `columnas`: [{titulo, valor(fila), num, acciones}]. */
export function tabla(columnas, filas, vacio = 'No hay registros.') {
    if (!filas.length) return el('div', { class: 'vacio' }, vacio);
    return el('div', { class: 'tabla-scroll' },
        el('table', {},
            el('thead', {}, el('tr', {}, columnas.map(c => el('th', { class: c.num ? 'num' : null }, c.titulo)))),
            el('tbody', {}, filas.map(f => el('tr', {}, columnas.map(c =>
                el('td', { class: claseCelda(c) }, c.valor(f))))))
        )
    );
}

function claseCelda(columna) {
    if (columna.num) return 'num';
    return columna.acciones ? 'acciones-celda' : null;
}

/** Cabecera de cada vista: título, subtítulo opcional y botón principal. */
export function encabezado(titulo, boton, subtitulo) {
    return el('div', { class: 'encabezado' },
        el('div', {}, el('h2', {}, titulo), subtitulo ? el('p', { class: 'subtitulo' }, subtitulo) : null),
        boton);
}

/** Saludo según la hora del día. */
export function saludo() {
    const hora = new Date().getHours();
    if (hora < 12) return 'Buenos días';
    return hora < 19 ? 'Buenas tardes' : 'Buenas noches';
}

/** Ícono SVG de trazo a partir de los atributos `d` de sus paths. */
export function icono(...trazos) {
    const ns = 'http://www.w3.org/2000/svg';
    const svg = document.createElementNS(ns, 'svg');
    svg.setAttribute('viewBox', '0 0 24 24');
    for (const d of trazos) {
        const path = document.createElementNS(ns, 'path');
        path.setAttribute('d', d);
        svg.append(path);
    }
    return svg;
}

// ---------- Diálogo de formulario genérico ----------

function crearControl(campo, valor) {
    if (campo.tipo === 'select') {
        return el('select', { name: campo.nombre, required: campo.requerido !== false },
            campo.opciones.map(o => {
                const op = typeof o === 'object' ? o : { valor: o, texto: o };
                return el('option', { value: op.valor, selected: String(op.valor) === String(valor) }, op.texto);
            }));
    }
    return el('input', {
        name: campo.nombre, type: campo.tipo || 'text', value: valor, step: campo.paso, min: campo.min,
        required: campo.requerido !== false,
    });
}

function leerValores(form, campos) {
    const valores = {};
    for (const c of campos) {
        const crudo = form.elements[c.nombre].value.trim();
        valores[c.nombre] = c.tipo === 'number' && crudo !== '' ? Number(crudo) : crudo;
    }
    return valores;
}

/**
 * Abre un formulario modal. `campos`: [{nombre, etiqueta, tipo, opciones, paso, min, requerido}].
 * `guardar(valores)` debe devolver una promesa; si falla, el error se muestra en el diálogo.
 */
export function abrirFormulario(titulo, campos, valoresIniciales, guardar) {
    const dialogo = document.getElementById('dialogo');
    const form = document.getElementById('form-dialogo');
    const error = document.getElementById('dialogo-error');

    document.getElementById('dialogo-titulo').textContent = titulo;
    error.textContent = '';
    document.getElementById('dialogo-campos').replaceChildren(...campos.map(c =>
        el('label', {}, c.etiqueta, crearControl(c, valoresIniciales?.[c.nombre] ?? ''))));

    form.onsubmit = async (evento) => {
        evento.preventDefault();
        try {
            await guardar(leerValores(form, campos));
            dialogo.close();
        } catch (e) {
            error.textContent = e.message;
        }
    };
    document.getElementById('dialogo-cancelar').onclick = () => dialogo.close();
    dialogo.showModal();
}
