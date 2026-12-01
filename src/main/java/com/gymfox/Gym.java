package com.gymfox;

import java.util.*;
import java.math.*;
import java.time.*;
import java.util.concurrent.TimeUnit;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.web.csrf.CsrfToken;

import com.fasterxml.jackson.databind.ObjectMapper;

@RestController
@RequestMapping("/api")
public class Gym {

    private final JdbcTemplate db;
    private final ObjectMapper json;

    @Value("${gymfox.python}")
    String python;

    @Value("${gymfox.prolog}")
    String prolog;

    // Constructor
    Gym(JdbcTemplate db, ObjectMapper json) {
        this.db = db;
        this.json = json;
    }

    // ==================================================
    // MODELOS DE DATOS
    // ==================================================

    record Socio(
            String nombre,
            String dni,
            boolean activo) {
    }

    record Pago(
            long socioId,
            long planId,
            int descuento) {
    }

    // ==================================================
    // MÉTODOS AUXILIARES
    // ==================================================

    void check(boolean ok, String msg) {

        if (!ok) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    msg);
        }
    }

    String run(List<String> cmd) {

        try {

            Process p = new ProcessBuilder(cmd)
                    .redirectErrorStream(true)
                    .start();

            if (!p.waitFor(10, TimeUnit.SECONDS)) {
                p.destroyForcibly();
                throw new Exception("timeout");
            }

            String s = new String(
                    p.getInputStream().readAllBytes(),
                    java.nio.charset.StandardCharsets.UTF_8).trim();

            if (p.exitValue() != 0) {
                throw new Exception(s);
            }

            return s;

        } catch (Exception e) {

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Motor externo no disponible",
                    e);
        }
    }

    // ==================================================
    // SEGURIDAD
    // ==================================================

    @GetMapping("/csrf")
    public Object csrf(CsrfToken t) {

        return Map.of(
                "token", t.getToken(),
                "header", t.getHeaderName());
    }

    // ==================================================
    // GESTIÓN DE SOCIOS
    // ==================================================

    // Listar socios
    @GetMapping("/socios")
    public Object socios() {

        return db.queryForList(
                "SELECT * FROM socios ORDER BY id DESC");
    }

    // Validar datos del socio
    void validar(Socio s) {

        check(
                s.nombre() != null
                        && !s.nombre().isBlank()
                        && s.nombre().length() <= 100
                        && s.dni() != null
                        && s.dni().matches("[0-9]{8}"),

                "Nombre y DNI de 8 dígitos requeridos");
    }

    // Registrar socio
    @PostMapping("/socios")
    public void crear(@RequestBody Socio s) {

        validar(s);

        db.update(
                "INSERT INTO socios(nombre, dni, activo) VALUES(?, ?, ?)",
                s.nombre(),
                s.dni(),
                s.activo());
    }

    // Actualizar socio
    @PutMapping("/socios/{id}")
    public void editar(
            @PathVariable long id,
            @RequestBody Socio s) {

        validar(s);

        check(
                db.update(
                        "UPDATE socios SET nombre=?, dni=?, activo=? WHERE id=?",
                        s.nombre(),
                        s.dni(),
                        s.activo(),
                        id) > 0,

                "Socio inexistente");
    }

    // Dar de baja a un socio
    @DeleteMapping("/socios/{id}")
    public void baja(@PathVariable long id) {

        db.update(
                "UPDATE socios SET activo=false WHERE id=?",
                id);
    }

    // ==================================================
    // GESTIÓN DE PLANES
    // ==================================================

    @GetMapping("/planes")
    public Object planes() {

        return db.queryForList(
                "SELECT * FROM planes");
    }

    // ==================================================
    // GESTIÓN DE PAGOS
    // ==================================================

    // Listar pagos
    @GetMapping("/pagos")
    public Object pagos() {

        return db.queryForList("""
                SELECT
                    p.*,
                    s.nombre socio,
                    l.nombre plan
                FROM pagos p
                JOIN socios s ON s.id = p.socio_id
                JOIN planes l ON l.id = p.plan_id
                ORDER BY p.id DESC
                """);
    }

    // Registrar pago
    @PostMapping("/pagos")
    @Transactional
    public void pagar(@RequestBody Pago p) {

        // Validar descuento
        check(
                p.descuento() >= 0 && p.descuento() <= 30,
                "Descuento de 0 a 30");

        // Verificar estado del socio
        Boolean activo = db.queryForObject(
                "SELECT activo FROM socios WHERE id=? FOR UPDATE",
                Boolean.class,
                p.socioId());

        check(
                Boolean.TRUE.equals(activo),
                "Socio inactivo");

        // Obtener información del plan
        var plan = db.queryForMap(
                "SELECT * FROM planes WHERE id=?",
                p.planId());

        // Paradigma funcional: Python
        var importe = new BigDecimal(
                run(
                        List.of(
                                python,
                                "paradigmas/ventas.py",
                                "importe",
                                plan.get("precio").toString(),
                                String.valueOf(p.descuento()))));

        LocalDate hoy = LocalDate.now();

        // Consultar último vencimiento
        java.sql.Date ultima = db.queryForObject(
                "SELECT MAX(vence) FROM pagos WHERE socio_id=?",
                java.sql.Date.class,
                p.socioId());

        // Calcular fecha de inicio
        LocalDate inicio = ultima != null
                && !ultima.toLocalDate().isBefore(hoy)
                        ? ultima.toLocalDate().plusDays(1)
                        : hoy;

        // Registrar pago en MySQL
        db.update("""
                INSERT INTO pagos(
                    socio_id,
                    plan_id,
                    importe,
                    fecha,
                    inicio,
                    vence
                )
                VALUES (?, ?, ?, ?, ?, ?)
                """,

                p.socioId(),
                p.planId(),
                importe,
                hoy,
                inicio,
                inicio.plusDays(
                        ((Number) plan.get("dias")).intValue() - 1));
    }

    // ==================================================
    // CONTROL DE ACCESO - PROLOG
    // ==================================================

    @PostMapping("/accesos/{id}")
    public Object acceso(@PathVariable long id) {

        // Verificar si el socio está activo
        boolean activo = Boolean.TRUE.equals(
                db.queryForObject(
                        "SELECT activo FROM socios WHERE id=?",
                        Boolean.class,
                        id));

        // Verificar vigencia de la membresía
        boolean vigente = db.queryForObject("""
                SELECT COUNT(*)
                FROM pagos
                WHERE socio_id=?
                AND CURRENT_DATE BETWEEN inicio AND vence
                """,
                Integer.class,
                id) > 0;

        // Paradigma lógico: Prolog
        String r = run(
                List.of(
                        prolog,
                        "-q",
                        "-s",
                        "paradigmas/reglas.pl",
                        "-g",
                        "acceso("
                                + (activo ? "activo" : "inactivo")
                                + ","
                                + (vigente ? "vigente" : "vencido")
                                + "),halt"));

        // Validar respuesta de Prolog
        check(
                r.equals("permitido") || r.equals("denegado"),
                "Respuesta lógica inválida");

        // Registrar resultado del acceso
        db.update(
                "INSERT INTO accesos(socio_id, permitido) VALUES(?, ?)",
                id,
                r.equals("permitido"));

        return Map.of("resultado", r);
    }

    // Listar historial de accesos
    @GetMapping("/accesos")
    public Object accesos() {

        return db.queryForList("""
                SELECT
                    a.*,
                    s.nombre
                FROM accesos a
                JOIN socios s ON s.id = a.socio_id
                ORDER BY a.id DESC
                LIMIT 100
                """);
    }

    // ==================================================
    // REPORTES DE VENTAS - PYTHON
    // ==================================================

    @GetMapping("/reportes")
    public Object reporte(
            @RequestParam int anio,
            @RequestParam int mes) throws Exception {

        // Validar periodo
        check(
                anio >= 2000
                        && anio <= 2100
                        && mes >= 1
                        && mes <= 12,

                "Periodo inválido");

        // Preparar ejecución de Python
        var cmd = new ArrayList<>(
                List.of(
                        python,
                        "paradigmas/ventas.py",
                        "resumen"));

        // Consultar pagos por año y mes
        db.queryForList("""
                SELECT importe
                FROM pagos
                WHERE YEAR(fecha)=?
                AND MONTH(fecha)=?
                """,
                BigDecimal.class,
                anio,
                mes)
                .stream()
                .map(BigDecimal::toPlainString)
                .forEach(cmd::add);

        // Retornar resultado en formato JSON
        return json.readTree(run(cmd));
    }
}