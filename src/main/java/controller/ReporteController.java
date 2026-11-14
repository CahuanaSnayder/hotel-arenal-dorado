package controller;

import patterns.creational.factory.ReporteFactory;
import patterns.creational.factory.TipoReporte;

/** GRASP Controller: reportes (Factory Method). */
public class ReporteController extends ControladorBase {

    private final ReporteFactory reporteFactory;

    public ReporteController(Repositorios r, MensajeOperacion mensajes) {
        super(mensajes);
        this.reporteFactory = new ReporteFactory(r.huespedes(), r.habitaciones(), r.reservas());
    }

    public String huesped(int idHuesped) {
        return generar(TipoReporte.HUESPED, idHuesped);
    }

    public String ocupacion() {
        return generar(TipoReporte.OCUPACION_GENERAL, null);
    }

    private String generar(TipoReporte tipo, Integer idReferencia) {
        String reporte = consultar(() -> reporteFactory.crear(tipo).generar(idReferencia), null);
        return reporte != null ? reporte : "No se pudo generar el reporte: " + ultimoMensaje();
    }
}
