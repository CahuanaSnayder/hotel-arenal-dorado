package view;

import controller.SistemaController;
import model.Huesped;
import util.UIEstilos;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;

@SuppressWarnings("this-escape")
public class FrmReportes extends JFrame {

    private static final long serialVersionUID = 1L;

    private transient final SistemaController controller;
    private final JComboBox<Huesped> cboHuesped = new JComboBox<>();
    private final JTextArea txtReporte = new JTextArea();

    public FrmReportes(SistemaController controller) {
        this.controller = controller;
        UIEstilos.configurarVentana(this, "Reportes del Hotel", 720, 560);
        add(UIEstilos.crearPanelSuperior("Reportes", crearPanelOpciones()), BorderLayout.NORTH);
        add(crearAreaReporte(), BorderLayout.CENTER);
    }

    // La vista solo pide el reporte; ReporteFactory decide la clase concreta.
    private JPanel crearPanelOpciones() {
        controller.huespedes().listar().forEach(cboHuesped::addItem);
        JButton btnHuesped = new JButton("Reporte por huésped");
        JButton btnGeneral = new JButton("Reporte general de ocupación");
        UIEstilos.estilizarBotonPrimario(btnHuesped);
        UIEstilos.estilizarBotonPrimario(btnGeneral);
        btnHuesped.addActionListener(e -> mostrarReporteHuesped());
        btnGeneral.addActionListener(e -> txtReporte.setText(controller.reportes().ocupacion()));

        JPanel panelOpciones = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 10));
        panelOpciones.setBackground(UIEstilos.COLOR_FONDO);
        panelOpciones.add(UIEstilos.crearEtiqueta("Huésped:"));
        panelOpciones.add(cboHuesped);
        panelOpciones.add(btnHuesped);
        panelOpciones.add(btnGeneral);
        return panelOpciones;
    }

    private JScrollPane crearAreaReporte() {
        txtReporte.setEditable(false);
        txtReporte.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        txtReporte.setBorder(new EmptyBorder(10, 10, 10, 10));
        JScrollPane scroll = new JScrollPane(txtReporte);
        scroll.setBorder(new EmptyBorder(0, 20, 20, 20));
        return scroll;
    }

    private void mostrarReporteHuesped() {
        Huesped huesped = (Huesped) cboHuesped.getSelectedItem();
        txtReporte.setText(huesped == null
                ? "No hay huéspedes registrados."
                : controller.reportes().huesped(huesped.getIdHuesped()));
    }
}
