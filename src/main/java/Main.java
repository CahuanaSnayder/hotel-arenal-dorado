import config.ConexionPostgres;
import config.ContenedorDependencias;
import controller.SistemaController;
import view.FrmLogin;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

public class Main {

    public static void main(String[] args) {
        System.out.println("======================================");
        System.out.println(" SISTEMA DE RESERVAS DE HOTEL ");
        System.out.println(" PostgreSQL + Patrones GoF y GRASP");
        System.out.println("======================================");

        aplicarApariencia();
        ConexionPostgres conexion = ConexionPostgres.getInstancia();
        try {
            conexion.probarConexion();
        } catch (RuntimeException e) {
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(
                    null,
                    e.getMessage(),
                    "Error de conexión con PostgreSQL",
                    JOptionPane.ERROR_MESSAGE
            ));
            return;
        }
        try {
            new config.InicializadorBaseDatos(conexion).preparar(); // crea o actualiza las tablas
        } catch (RuntimeException e) {
            System.err.println("Aviso: no se pudo actualizar la base de datos: " + e.getMessage());
        }

        // Composition Root: el grafo de objetos se arma una sola vez y se reutiliza en cada sesión.
        SistemaController controller = new SistemaController(ContenedorDependencias.postgres(conexion));
        SwingUtilities.invokeLater(() -> new FrmLogin(controller).setVisible(true));
    }

    private static void aplicarApariencia() {
        try {
            for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    UIManager.setLookAndFeel(info.getClassName());
                    break;
                }
            }
        } catch (Exception e) {
            System.out.println("No se pudo aplicar Nimbus; se utilizará el estilo predeterminado.");
        }
    }
}
