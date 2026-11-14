package controller;

import dao.ConsumoDAO;
import dao.HabitacionDAO;
import dao.HuespedDAO;
import dao.ReservaDAO;
import dao.ServicioDAO;
import dao.UsuarioDAO;
import repository.ConsumoRepository;
import repository.HabitacionRepository;
import repository.HuespedRepository;
import repository.ReservaRepository;
import repository.ServicioRepository;
import repository.UsuarioRepository;

/** Agrupa los repositorios que usan los controladores (DIP: se depende de interfaces). */
public record Repositorios(
        UsuarioRepository usuarios,
        HuespedRepository huespedes,
        HabitacionRepository habitaciones,
        ServicioRepository servicios,
        ReservaRepository reservas,
        ConsumoRepository consumos) {

    /** Implementaciones concretas sobre PostgreSQL. */
    public static Repositorios postgres() {
        return new Repositorios(new UsuarioDAO(), new HuespedDAO(), new HabitacionDAO(),
                new ServicioDAO(), new ReservaDAO(), new ConsumoDAO());
    }
}
