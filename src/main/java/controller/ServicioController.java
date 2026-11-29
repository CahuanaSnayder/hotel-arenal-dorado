package controller;

import security.Permisos.Modulo;
import model.Servicio;
import service.ServicioHotelService;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

/** GRASP Controller: catálogo de servicios adicionales. */
public class ServicioController extends ControladorBase {

    private final ServicioHotelService service;

    public ServicioController(ServicioHotelService service, ContextoSesion contexto) {
        super(contexto);
        this.service = service;
    }

    public boolean registrar(String nombre, BigDecimal precio) {
        return modificar(Modulo.SERVICIOS, () -> service.registrar(nombre, precio), "Servicio registrado correctamente.");
    }

    public boolean actualizar(int id, String nombre, BigDecimal precio) {
        return modificar(Modulo.SERVICIOS, () -> service.actualizar(id, nombre, precio), "Servicio actualizado correctamente.");
    }

    public boolean eliminar(int id) {
        return modificar(Modulo.SERVICIOS, () -> service.eliminar(id), "Servicio eliminado correctamente.");
    }

    public List<Servicio> listar() {
        return consultar(service::listar, Collections.emptyList());
    }
}
