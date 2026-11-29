package patterns.behavioral.strategy;

import java.time.LocalDate;
import java.time.Month;
import java.util.EnumSet;
import java.util.Set;

/**
 * Decide la temporada según la fecha de ingreso, para que el cliente de la web no tenga
 * que elegirla. El resultado se usa con {@link TarifaSelector} para escoger la estrategia.
 *
 * Calendario del hotel (Ica):
 * - ALTA: verano (diciembre a marzo, incluye la Vendimia de marzo) y julio (Fiestas Patrias).
 * - BAJA: mayo, junio, septiembre y octubre.
 * - REGULAR: el resto del año.
 */
public class CalendarioTemporadas {

    private static final Set<Month> ALTA = EnumSet.of(Month.DECEMBER, Month.JANUARY, Month.FEBRUARY,
            Month.MARCH, Month.JULY);
    private static final Set<Month> BAJA = EnumSet.of(Month.MAY, Month.JUNE, Month.SEPTEMBER, Month.OCTOBER);

    public String temporadaPara(LocalDate ingreso) {
        if (ingreso == null) {
            throw new IllegalArgumentException("Indique la fecha de ingreso.");
        }
        Month mes = ingreso.getMonth();
        if (ALTA.contains(mes)) {
            return "ALTA";
        }
        return BAJA.contains(mes) ? "BAJA" : "REGULAR";
    }
}
