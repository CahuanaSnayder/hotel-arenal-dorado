package security;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Limita cuántas veces puede ocurrir algo en una ventana de tiempo (ventana deslizante).
 * Se usa contra la fuerza bruta en el login y contra el abuso de la API pública.
 * Es seguro para varios hilos y no depende de Spring, así lo usan Swing y la web.
 */
public class LimitadorIntentos {

    private final int maximo;
    private final Duration ventana;
    private final Clock reloj;
    private final Map<String, Deque<Long>> registros = new ConcurrentHashMap<>();

    public LimitadorIntentos(int maximo, Duration ventana) {
        this(maximo, ventana, Clock.systemUTC());
    }

    public LimitadorIntentos(int maximo, Duration ventana, Clock reloj) {
        if (maximo <= 0 || ventana.isNegative() || ventana.isZero()) {
            throw new IllegalArgumentException("Configuración de límite inválida.");
        }
        this.maximo = maximo;
        this.ventana = ventana;
        this.reloj = reloj;
    }

    /** true si la clave ya alcanzó el máximo dentro de la ventana. */
    public boolean estaBloqueado(String clave) {
        Deque<Long> marcas = registros.get(clave);
        if (marcas == null) {
            return false;
        }
        synchronized (marcas) {
            depurar(marcas);
            return marcas.size() >= maximo;
        }
    }

    /** Registra un evento (por ejemplo, un intento fallido). */
    public void registrar(String clave) {
        Deque<Long> marcas = registros.computeIfAbsent(clave, k -> new ArrayDeque<>());
        synchronized (marcas) {
            depurar(marcas);
            marcas.addLast(reloj.millis());
        }
        if (registros.size() > 10_000) {
            limpiar();
        }
    }

    /** Registra el evento y devuelve true si todavía está permitido (no superó el máximo). */
    public boolean intentar(String clave) {
        if (estaBloqueado(clave)) {
            return false;
        }
        registrar(clave);
        return true;
    }

    /** Olvida la clave (por ejemplo, tras un login correcto). */
    public void reiniciar(String clave) {
        registros.remove(clave);
    }

    public long minutosDeBloqueo() {
        return Math.max(1, ventana.toMinutes());
    }

    private void depurar(Deque<Long> marcas) {
        long limite = reloj.millis() - ventana.toMillis();
        while (!marcas.isEmpty() && marcas.peekFirst() <= limite) {
            marcas.pollFirst();
        }
    }

    /** Evita que el mapa crezca sin límite con claves viejas. */
    private void limpiar() {
        registros.entrySet().removeIf(entrada -> {
            synchronized (entrada.getValue()) {
                depurar(entrada.getValue());
                return entrada.getValue().isEmpty();
            }
        });
    }
}
