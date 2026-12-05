package patterns.behavioral.observer;

import model.Huesped;
import model.Reserva;
import patterns.structural.adapter.correo.EnviadorCorreo;
import repository.HuespedRepository;

/** Avisa al huésped por correo cada vez que cambia su reserva (Observer + Adapter de correo). */
public class NotificacionHuespedObserver implements ReservaObserver {

    private final HuespedRepository huespedRepository;
    private final EnviadorCorreo correo;

    public NotificacionHuespedObserver(HuespedRepository huespedRepository, EnviadorCorreo correo) {
        this.huespedRepository = huespedRepository;
        this.correo = correo;
    }

    @Override
    public void actualizar(Reserva reserva, String evento) {
        Huesped huesped = huespedRepository.buscarPorId(reserva.getIdHuesped());
        if (huesped != null) {
            correo.enviar(huesped.getEmail(), huesped.getNombre(),
                    "Reserva #" + reserva.getIdReserva() + " · Hotel Arenal Dorado",
                    "Estimado(a) " + huesped.getNombre() + ": " + evento
                            + ". Estado actual: " + reserva.getEstado()
                            + ". Total: S/ " + reserva.getTotal().toPlainString() + ".");
        }
    }
}
