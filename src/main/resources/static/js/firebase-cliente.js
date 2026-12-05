// Firebase Authentication en el navegador (Google y correo/contraseña).
// El navegador solo obtiene un "ID token"; quien decide si la persona entra es el servidor,
// que verifica la firma del token con las claves públicas de Google.
// La configuración (apiKey, authDomain...) es pública por diseño y la entrega /api/publico/config.

const VERSION = '10.14.1';
let auth = null;
let fb = null;

/** Carga Firebase solo si el servidor lo tiene configurado. Devuelve true si quedó listo. */
export async function iniciarFirebase() {
    if (auth) return true;
    let config;
    try {
        config = (await (await fetch('/api/publico/config')).json()).firebase;
    } catch {
        return false;
    }
    if (!config) return false;
    const app = await import(`https://www.gstatic.com/firebasejs/${VERSION}/firebase-app.js`);
    fb = await import(`https://www.gstatic.com/firebasejs/${VERSION}/firebase-auth.js`);
    auth = fb.getAuth(app.initializeApp(config));
    auth.languageCode = 'es';
    // La sesión real la guarda el servidor: no se deja la sesión de Firebase en el navegador.
    await fb.setPersistence(auth, fb.inMemoryPersistence);
    return true;
}

/** Ventana de Google; devuelve el ID token para enviarlo al servidor. */
export async function tokenConGoogle() {
    const proveedor = new fb.GoogleAuthProvider();
    proveedor.setCustomParameters({ prompt: 'select_account' });
    const r = await fb.signInWithPopup(auth, proveedor);
    return tokenYSalir(r.user);
}

/** Correo y contraseña (cuenta creada en la web). Exige el correo confirmado. */
export async function tokenConCorreo(email, contrasena) {
    const r = await fb.signInWithEmailAndPassword(auth, email, contrasena);
    if (!r.user.emailVerified) {
        await fb.sendEmailVerification(r.user);
        await fb.signOut(auth);
        throw new Error('Primero confirme su correo: le reenviamos el enlace de verificación.');
    }
    return tokenYSalir(r.user);
}

/** Crea la cuenta y envía el correo de verificación. */
export async function crearCuenta(nombre, email, contrasena) {
    const r = await fb.createUserWithEmailAndPassword(auth, email, contrasena);
    await fb.updateProfile(r.user, { displayName: nombre });
    await fb.sendEmailVerification(r.user);
    await fb.signOut(auth);
}

/** Firebase envía el correo con el enlace para elegir una nueva contraseña. */
export async function enviarRestablecimiento(email) {
    await fb.sendPasswordResetEmail(auth, email);
}

async function tokenYSalir(usuario) {
    const token = await usuario.getIdToken(true);
    await fb.signOut(auth);
    return token;
}

/** Traduce los códigos de error de Firebase a mensajes claros. */
export function mensajeFirebase(e) {
    const mensajes = {
        'auth/popup-closed-by-user': 'Se cerró la ventana de Google antes de terminar.',
        'auth/cancelled-popup-request': 'Se cerró la ventana de Google antes de terminar.',
        'auth/popup-blocked': 'El navegador bloqueó la ventana de Google. Permita las ventanas emergentes.',
        'auth/invalid-credential': 'Correo o contraseña incorrectos.',
        'auth/wrong-password': 'Correo o contraseña incorrectos.',
        'auth/user-not-found': 'Correo o contraseña incorrectos.',
        'auth/invalid-email': 'El correo no es válido.',
        'auth/email-already-in-use': 'Ese correo ya tiene una cuenta. Inicie sesión o restablezca la contraseña.',
        'auth/weak-password': 'La contraseña debe tener al menos 6 caracteres.',
        'auth/too-many-requests': 'Demasiados intentos. Espere unos minutos.',
        'auth/unauthorized-domain': 'Este dominio no está autorizado en Firebase (Authentication → Settings → Authorized domains).',
        'auth/operation-not-allowed': 'Este método de acceso no está habilitado en Firebase.',
        'auth/network-request-failed': 'Sin conexión con Google. Revise su internet.',
    };
    return mensajes[e?.code] || e?.message || 'No se pudo completar el inicio de sesión.';
}
