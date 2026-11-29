package controller;

import model.Servicio;
import service.ServicioHotelService;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

/** GRASP Controller: catálogo de servicios adicionales. */
public class ServicioController extends ControladorBase {

    private final ServicioHotelService service;

    public ServicioController(ServicioHotelService service, MensajeOperacion mensajes) {
        super(mensajes);
        this.service = service;
    }

    public boolean registrar(String nombre, BigDecimal precio) {
        return ejecutar(() -> service.registrar(nombre, precio), "Servicio registrado correctamente.");
    }

    public boolean actualizar(int id, String nombre, BigDecimal precio) {
        return ejecutar(() -> service.actualizar(id, nombre, precio), "Servicio actualizado correctamente.");
    }

    public boolean eliminar(int id) {
        return ejecutar(() -> service.eliminar(id), "Servicio eliminado correctamente.");
    }

    public List<Servicio> listar() {
        return consultar(service::listar, Collections.emptyList());
    }
}
