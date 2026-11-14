package controller;

import model.ConsumoServicio;
import model.Reserva;
import patterns.behavioral.observer.AuditoriaReservaObserver;
import patterns.behavioral.observer.NotificacionHuespedObserver;
import patterns.behavioral.observer.ReservaEventManager;
import patterns.behavioral.strategy.TarifaSelector;
import patterns.structural.adapter.PagoExternoAdapter;
import patterns.structural.adapter.ServicioPagoExterno;
import patterns.structural.facade.ReservaFacade;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

/**
 * GRASP Controller: recibe las acciones de la vista de reservas, las ejecuta
 * sobre el Facade y traduce el resultado en mensajes para el usuario.
 */
public class ReservaController extends ControladorBase {

    private final ReservaFacade facade;

    public ReservaController(Repositorios repositorios, MensajeOperacion mensajes) {
        super(mensajes);
        this.facade = crearFacade(repositorios);
    }

    private static ReservaFacade crearFacade(Repositorios r) {
        ReservaEventManager eventos = new ReservaEventManager();
        eventos.suscribir(new AuditoriaReservaObserver());
        eventos.suscribir(new NotificacionHuespedObserver(r.huespedes()));
        return new ReservaFacade(r.huespedes(), r.habitaciones(), r.servicios(), r.reservas(), r.consumos(),
                new TarifaSelector(), new PagoExternoAdapter(new ServicioPagoExterno()), eventos);
    }

    public boolean registrar(int idHuesped, int idHabitacion, LocalDate ingreso, LocalDate salida, String temporada) {
        return ejecutar(() -> {
            Reserva reserva = facade.registrarReserva(idHuesped, idHabitacion, ingreso, salida, temporada);
            informar("Reserva #" + reserva.getIdReserva() + " registrada. Hospedaje: S/ "
                    + reserva.getCostoHospedaje().toPlainString());
            return true;
        }, null);
    }

    public boolean confirmar(int idReserva) {
        return ejecutar(() -> {
            informar("Reserva confirmada. Pago aprobado: " + facade.confirmarReserva(idReserva));
            return true;
        }, null);
    }

    public boolean checkIn(int idReserva) {
        return ejecutar(() -> facade.registrarCheckIn(idReserva), "Check-in registrado correctamente.");
    }

    public boolean checkOut(int idReserva) {
        return ejecutar(() -> {
            informar("Check-out registrado. Cobro de servicios: " + facade.registrarCheckOut(idReserva));
            return true;
        }, null);
    }

    public boolean cancelar(int idReserva) {
        return ejecutar(() -> facade.cancelarReserva(idReserva), "Reserva cancelada correctamente.");
    }

    public boolean eliminar(int idReserva) {
        return ejecutar(() -> facade.eliminarReserva(idReserva), "Reserva eliminada correctamente.");
    }

    public List<Reserva> listar() {
        return consultar(facade::listarReservas, Collections.emptyList());
    }

    public Reserva buscar(int idReserva) {
        return consultar(() -> facade.buscarReserva(idReserva), null);
    }

    public List<String> temporadas() {
        return consultar(facade::temporadas, List.of("REGULAR"));
    }

    public boolean agregarConsumo(int idReserva, int idServicio, int cantidad) {
        return ejecutar(() -> facade.agregarConsumo(idReserva, idServicio, cantidad),
                "Servicio agregado y total recalculado.");
    }

    public boolean eliminarConsumo(int idConsumo) {
        return ejecutar(() -> facade.eliminarConsumo(idConsumo), "Servicio retirado y total recalculado.");
    }

    public List<ConsumoServicio> listarConsumos(int idReserva) {
        return consultar(() -> facade.listarConsumos(idReserva), Collections.emptyList());
    }
}
