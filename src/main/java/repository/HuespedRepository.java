package repository;

import model.Huesped;

import java.util.List;

/* Interface pequeña para cumplir ISP y permitir DIP. */
public interface HuespedRepository {
    /** Registra el huésped y le asigna el id generado. */
    boolean registrar(Huesped huesped);
    List<Huesped> listar();
    Huesped buscarPorId(int idHuesped);
    Huesped buscarPorDocumento(String documento);

    /** Busca por correo sin distinguir mayúsculas (cuenta del cliente en la web). */
    default Huesped buscarPorEmail(String email) {
        return email == null ? null : listar().stream()
                .filter(h -> email.trim().equalsIgnoreCase(h.getEmail()))
                .findFirst().orElse(null);
    }
    boolean actualizar(Huesped huesped);
    boolean eliminar(int idHuesped);
}
