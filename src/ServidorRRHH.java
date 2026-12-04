import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;

public class ServidorRRHH {
    private static final int PUERTO = 59420;

    public static void main(String[] args) {
        System.out.println("Servidor RRHH iniciado y escuchando en el puerto " + PUERTO);

        try (ServerSocket servidor = new ServerSocket(PUERTO)) {
            while (true) {
                Socket cliente = servidor.accept();
                new Thread(new ManejadorPeticion(cliente)).start();
            }
        } catch (IOException e) {
            System.out.println("Error en ServidorRRHH: " + e.getMessage());
        }
    }

    private static class ManejadorPeticion implements Runnable {
        private final Socket socket;

        public ManejadorPeticion(Socket socket) {
            this.socket = socket;
        }

        @Override
        public void run() {
            try (
                    BufferedReader entrada = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                    PrintWriter salida = new PrintWriter(socket.getOutputStream(), true)
            ) {
                String peticion;
                while ((peticion = entrada.readLine()) != null) {
                    if (peticion.equalsIgnoreCase("SALIR") || peticion.equalsIgnoreCase("CHAO")) {
                        salida.println("FIN_SESION");
                        break;
                    }

                    String respuesta = procesarPeticion(peticion);
                    // Se envian los resultados al socket cliente y se cierra el bloque con FIN_RESPUESTA
                    salida.println(respuesta);
                    salida.println("FIN_RESPUESTA");
                }
            } catch (IOException e) {
                System.out.println("Cliente desconectado: " + e.getMessage());
            } finally {
                try {
                    socket.close();
                } catch (IOException ignored) {
                }
            }
        }

        private String procesarPeticion(String linea) {
            // Formato esperado: OPERACION|campo1|campo2|...
            String[] partes = linea.split("\\|", -1);
            String op = partes[0].trim().toUpperCase();

            try {
                switch (op) {
                    case "INSERT":
                        if (partes.length < 11) {
                            return "ERROR: Faltan parametros para INSERT.";
                        }
                        return insertarEmpleado(partes);

                    case "UPDATE":
                        if (partes.length < 5) {
                            return "ERROR: Faltan parametros para UPDATE.";
                        }
                        return actualizarEmpleado(partes);

                    case "SELECT":
                        if (partes.length < 2) {
                            return "ERROR: Debe indicar el ID del empleado.";
                        }
                        return consultarEmpleado(partes[1].trim());

                    case "DELETE":
                        if (partes.length < 3) {
                            return "ERROR: Faltan parametros para DELETE (retiro a historico).";
                        }
                        return retirarEmpleadoTransaccional(partes[1].trim(), partes[2].trim());

                    case "CREAR_TODO":
                        if (partes.length < 20) {
                            return "ERROR: Faltan parametros para crear la jerarquia completa.";
                        }
                        return crearJerarquiaCompleta(partes);

                    case "CAMBIO_UBICACION":
                        if (partes.length < 7) {
                            return "ERROR: Faltan parametros para CAMBIO_UBICACION.";
                        }
                        return cambiarDireccionYCiudad(partes);

                    default:
                        return "ERROR: Operacion no soportada (" + op + ").";
                }
            } catch (SQLException e) {
                return "ERROR SQL: " + e.getMessage();
            } catch (IllegalArgumentException e) {
                return "ERROR DE FORMATO: " + e.getMessage();
            }
        }

        // CAMBIO_UBICACION|emplId|paisId|ciudId|ciudNombre|localizId|nuevaDireccion
        private String cambiarDireccionYCiudad(String[] p) throws SQLException {
            String emplId = p[1].trim();
            String paisId = p[2].trim();
            String ciudId = p[3].trim();
            String ciudNombre = p[4].trim();
            String localizId = p[5].trim();
            String nuevaDireccion = p[6].trim();

            String sqlDptoActual = "SELECT empl_dpto_ID FROM empleados WHERE empl_ID = ?";
            String sqlExisteCiud = "SELECT ciud_ID FROM ciudades WHERE ciud_ID = ?";
            String sqlInsertCiud = "INSERT INTO ciudades (ciud_ID, ciud_pais_ID, ciud_nombre) VALUES (?, ?, ?)";
            String sqlExisteLoc  = "SELECT localiz_ID FROM localizaciones WHERE localiz_ID = ?";
            String sqlInsertLoc  = "INSERT INTO localizaciones (localiz_ID, localiz_ciudad_ID, localiz_direccion) VALUES (?, ?, ?)";
            String sqlUpdateLoc  = "UPDATE localizaciones SET localiz_ciudad_ID = ?, localiz_direccion = ? WHERE localiz_ID = ?";
            String sqlVincularDpto = "UPDATE departamentos SET localiz_ID = ? WHERE dpto_ID = ?";

            Connection conn = null;
            try {
                conn = ConexionBD.obtenerConexion();
                conn.setAutoCommit(false);

                String dptoActual;
                try (PreparedStatement psEmpl = conn.prepareStatement(sqlDptoActual)) {
                    psEmpl.setString(1, emplId);
                    try (ResultSet rs = psEmpl.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            return "AVISO: No existe el empleado " + emplId + ".";
                        }
                        dptoActual = rs.getString("empl_dpto_ID");
                    }
                }

                boolean ciudadExiste;
                try (PreparedStatement psCiud = conn.prepareStatement(sqlExisteCiud)) {
                    psCiud.setString(1, ciudId);
                    try (ResultSet rs = psCiud.executeQuery()) {
                        ciudadExiste = rs.next();
                    }
                }

                if (!ciudadExiste) {
                    try (PreparedStatement psInsCiud = conn.prepareStatement(sqlInsertCiud)) {
                        psInsCiud.setString(1, ciudId);
                        psInsCiud.setString(2, paisId);
                        psInsCiud.setString(3, ciudNombre);
                        psInsCiud.executeUpdate();
                    }
                }

                boolean locExiste;
                try (PreparedStatement psLoc = conn.prepareStatement(sqlExisteLoc)) {
                    psLoc.setString(1, localizId);
                    try (ResultSet rs = psLoc.executeQuery()) {
                        locExiste = rs.next();
                    }
                }

                if (locExiste) {
                    try (PreparedStatement psUpdLoc = conn.prepareStatement(sqlUpdateLoc)) {
                        psUpdLoc.setString(1, ciudId);
                        psUpdLoc.setString(2, nuevaDireccion);
                        psUpdLoc.setString(3, localizId);
                        psUpdLoc.executeUpdate();
                    }
                } else {
                    try (PreparedStatement psInsLoc = conn.prepareStatement(sqlInsertLoc)) {
                        psInsLoc.setString(1, localizId);
                        psInsLoc.setString(2, ciudId);
                        psInsLoc.setString(3, nuevaDireccion);
                        psInsLoc.executeUpdate();
                    }
                }

                if (dptoActual != null) {
                    try (PreparedStatement psDpto = conn.prepareStatement(sqlVincularDpto)) {
                        psDpto.setString(1, localizId);
                        psDpto.setString(2, dptoActual);
                        psDpto.executeUpdate();
                    }
                }

                conn.commit();
                return "EXITO: Direccion (" + nuevaDireccion + ") y ciudad (" + ciudNombre + ") actualizadas para el empleado " + emplId + ".";
            } catch (SQLException e) {
                if (conn != null) {
                    try {
                        conn.rollback();
                    } catch (SQLException ignored) {
                    }
                }
                return "ERROR EN TRANSACCION CAMBIO UBICACION (ROLLBACK): " + e.getMessage();
            } finally {
                if (conn != null) {
                    try {
                        conn.setAutoCommit(true);
                        conn.close();
                    } catch (SQLException ignored) {
                    }
                }
            }
        }

        // CREAR_TODO|paisId|paisNombre|ciudId|ciudNombre|localizId|direccion|dptoId|dptoNombre|cargoId|cargoNombre|sueldoMin|sueldoMax|emplId|pNombre|sNombre|email|fechaNac|sueldo|comision
        private String crearJerarquiaCompleta(String[] p) throws SQLException {
            String sqlPais = "INSERT INTO paises (pais_ID, pais_nombre) VALUES (?, ?)";
            String sqlCiud = "INSERT INTO ciudades (ciud_ID, ciud_pais_ID, ciud_nombre) VALUES (?, ?, ?)";
            String sqlLoc  = "INSERT INTO localizaciones (localiz_ID, localiz_ciudad_ID, localiz_direccion) VALUES (?, ?, ?)";
            String sqlDpto = "INSERT INTO departamentos (dpto_ID, dpto_nombre, localiz_ID) VALUES (?, ?, ?)";
            String sqlCarg = "INSERT INTO cargos (cargo_ID, cargo_nombre, cargo_sueldo_minimo, cargo_sueldo_maximo) VALUES (?, ?, ?, ?)";
            String sqlEmpl = "INSERT INTO empleados (empl_ID, empl_primer_nombre, empl_segundo_nombre, empl_email, " +
                    "empl_fecha_nac, empl_sueldo, empl_comision, empl_cargo_ID, empl_dpto_ID, empl_Gerente_ID, empl_estado) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, NULL, 'ACTIVO')";

            Connection conn = null;
            try {
                conn = ConexionBD.obtenerConexion();
                conn.setAutoCommit(false);

                try (PreparedStatement ps1 = conn.prepareStatement(sqlPais)) {
                    ps1.setString(1, p[1].trim());
                    ps1.setString(2, p[2].trim());
                    ps1.executeUpdate();
                }
                try (PreparedStatement ps2 = conn.prepareStatement(sqlCiud)) {
                    ps2.setString(1, p[3].trim());
                    ps2.setString(2, p[1].trim());
                    ps2.setString(3, p[4].trim());
                    ps2.executeUpdate();
                }
                try (PreparedStatement ps3 = conn.prepareStatement(sqlLoc)) {
                    ps3.setString(1, p[5].trim());
                    ps3.setString(2, p[3].trim());
                    ps3.setString(3, p[6].trim());
                    ps3.executeUpdate();
                }
                try (PreparedStatement ps4 = conn.prepareStatement(sqlDpto)) {
                    ps4.setString(1, p[7].trim());
                    ps4.setString(2, p[8].trim());
                    ps4.setString(3, p[5].trim());
                    ps4.executeUpdate();
                }
                try (PreparedStatement ps5 = conn.prepareStatement(sqlCarg)) {
                    ps5.setString(1, p[9].trim());
                    ps5.setString(2, p[10].trim());
                    ps5.setInt(3, Integer.parseInt(p[11].trim()));
                    ps5.setInt(4, Integer.parseInt(p[12].trim()));
                    ps5.executeUpdate();
                }
                try (PreparedStatement ps6 = conn.prepareStatement(sqlEmpl)) {
                    ps6.setString(1, p[13].trim());
                    ps6.setString(2, p[14].trim());
                    ps6.setString(3, p[15].trim().isEmpty() ? null : p[15].trim());
                    ps6.setString(4, p[16].trim());
                    ps6.setDate(5, Date.valueOf(p[17].trim()));
                    ps6.setInt(6, Integer.parseInt(p[18].trim()));
                    ps6.setBigDecimal(7, new java.math.BigDecimal(p[19].trim()));
                    ps6.setString(8, p[9].trim());
                    ps6.setString(9, p[7].trim());
                    ps6.executeUpdate();
                }

                conn.commit();
                return "EXITO: Pais, Ciudad, Localizacion, Departamento, Cargo y Empleado (" + p[13].trim() + ") creados en una misma transaccion.";
            } catch (SQLException e) {
                if (conn != null) {
                    try {
                        conn.rollback();
                    } catch (SQLException ignored) {
                    }
                }
                return "ERROR EN TRANSACCION (ROLLBACK ejecutado): " + e.getMessage();
            } finally {
                if (conn != null) {
                    try {
                        conn.setAutoCommit(true);
                        conn.close();
                    } catch (SQLException ignored) {
                    }
                }
            }
        }

        // INSERT|id|primerNombre|segundoNombre|email|fechaNac(YYYY-MM-DD)|sueldo|comision|cargoId|dptoId|gerenteId
        private String insertarEmpleado(String[] p) throws SQLException {
            String sql = "INSERT INTO empleados (empl_ID, empl_primer_nombre, empl_segundo_nombre, empl_email, " +
                    "empl_fecha_nac, empl_sueldo, empl_comision, empl_cargo_ID, empl_dpto_ID, empl_Gerente_ID, empl_estado) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'ACTIVO')";

            String gerente = p[10].trim().isEmpty() || p[10].trim().equalsIgnoreCase("NULL") ? null : p[10].trim();

            try (Connection conn = ConexionBD.obtenerConexion();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                conn.setAutoCommit(false);

                ps.setString(1, p[1].trim());
                ps.setString(2, p[2].trim());
                ps.setString(3, p[3].trim().isEmpty() ? null : p[3].trim());
                ps.setString(4, p[4].trim());
                ps.setDate(5, Date.valueOf(p[5].trim()));
                ps.setInt(6, Integer.parseInt(p[6].trim()));
                ps.setBigDecimal(7, new java.math.BigDecimal(p[7].trim()));
                ps.setString(8, p[8].trim());
                ps.setString(9, p[9].trim());
                if (gerente == null) {
                    ps.setNull(10, java.sql.Types.VARCHAR);
                } else {
                    ps.setString(10, gerente);
                }

                int filas = ps.executeUpdate();
                conn.commit();
                return filas > 0 ? "EXITO: Empleado " + p[1].trim() + " insertado correctamente." : "No se inserto el registro.";
            }
        }

        // UPDATE|id|nuevoSueldo|nuevoCargoId|nuevoDptoId
        private String actualizarEmpleado(String[] p) throws SQLException {
            String sql = "UPDATE empleados SET empl_sueldo = ?, empl_cargo_ID = ?, empl_dpto_ID = ? WHERE empl_ID = ?";

            try (Connection conn = ConexionBD.obtenerConexion();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                conn.setAutoCommit(false);

                ps.setInt(1, Integer.parseInt(p[2].trim()));
                ps.setString(2, p[3].trim());
                ps.setString(3, p[4].trim());
                ps.setString(4, p[1].trim());

                int filas = ps.executeUpdate();
                if (filas == 0) {
                    conn.rollback();
                    return "AVISO: No existe un empleado con ID " + p[1].trim() + ".";
                }
                conn.commit();
                return "EXITO: Empleado " + p[1].trim() + " actualizado correctamente.";
            }
        }

        // SELECT|id
        private String consultarEmpleado(String id) throws SQLException {
            String sql = "SELECT e.empl_ID, e.empl_primer_nombre, e.empl_segundo_nombre, e.empl_email, " +
                    "e.empl_sueldo, e.empl_estado, c.cargo_nombre, d.dpto_nombre, l.localiz_direccion, ci.ciud_nombre " +
                    "FROM empleados e " +
                    "LEFT JOIN cargos c ON e.empl_cargo_ID = c.cargo_ID " +
                    "LEFT JOIN departamentos d ON e.empl_dpto_ID = d.dpto_ID " +
                    "LEFT JOIN localizaciones l ON d.localiz_ID = l.localiz_ID " +
                    "LEFT JOIN ciudades ci ON l.localiz_ciudad_ID = ci.ciud_ID " +
                    "WHERE e.empl_ID = ?";

            try (Connection conn = ConexionBD.obtenerConexion();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, id);

                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return "AVISO: No se encontro el empleado con ID " + id + ".";
                    }
                    return "=== DETALLE EMPLEADO ===\n" +
                            "ID: " + rs.getString("empl_ID") + "\n" +
                            "Nombre: " + rs.getString("empl_primer_nombre") + " " +
                            (rs.getString("empl_segundo_nombre") != null ? rs.getString("empl_segundo_nombre") : "") + "\n" +
                            "Email: " + rs.getString("empl_email") + "\n" +
                            "Sueldo: " + rs.getInt("empl_sueldo") + "\n" +
                            "Estado: " + rs.getString("empl_estado") + "\n" +
                            "Cargo: " + rs.getString("cargo_nombre") + "\n" +
                            "Departamento: " + rs.getString("dpto_nombre") + "\n" +
                            "Direccion: " + rs.getString("localiz_direccion") + "\n" +
                            "Ciudad: " + rs.getString("ciud_nombre");
                }
            }
        }

        // DELETE|emplId|emphistId -> Inserta en historico y marca empl_estado = 'BORRADO' en una transaccion
        private String retirarEmpleadoTransaccional(String emplId, String histId) throws SQLException {
            String sqlConsulta = "SELECT empl_cargo_ID, empl_dpto_ID, empl_estado FROM empleados WHERE empl_ID = ?";
            String sqlHistorico = "INSERT INTO historico (emphist_ID, emphist_fecha_retiro, emphist_cargo_ID, emphist_dpto_ID, empl_ID) " +
                    "VALUES (?, ?, ?, ?, ?)";
            String sqlMarcarBorrado = "UPDATE empleados SET empl_estado = 'BORRADO' WHERE empl_ID = ?";

            Connection conn = null;
            try {
                conn = ConexionBD.obtenerConexion();
                conn.setAutoCommit(false);

                String cargoId;
                String dptoId;
                String estadoActual;

                try (PreparedStatement psCons = conn.prepareStatement(sqlConsulta)) {
                    psCons.setString(1, emplId);
                    try (ResultSet rs = psCons.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            return "AVISO: El empleado " + emplId + " no existe.";
                        }
                        cargoId = rs.getString("empl_cargo_ID");
                        dptoId = rs.getString("empl_dpto_ID");
                        estadoActual = rs.getString("empl_estado");
                    }
                }

                if ("BORRADO".equalsIgnoreCase(estadoActual)) {
                    conn.rollback();
                    return "AVISO: El empleado " + emplId + " ya estaba marcado como BORRADO.";
                }

                try (PreparedStatement psHist = conn.prepareStatement(sqlHistorico)) {
                    psHist.setString(1, histId);
                    psHist.setDate(2, Date.valueOf(LocalDate.now()));
                    psHist.setString(3, cargoId);
                    psHist.setString(4, dptoId);
                    psHist.setString(5, emplId);
                    psHist.executeUpdate();
                }

                try (PreparedStatement psUpd = conn.prepareStatement(sqlMarcarBorrado)) {
                    psUpd.setString(1, emplId);
                    psUpd.executeUpdate();
                }

                conn.commit();
                return "EXITO: Transaccion confirmada. Empleado " + emplId + " registrado en historico (" + histId + ") y marcado como BORRADO.";
            } catch (SQLException e) {
                if (conn != null) {
                    try {
                        conn.rollback();
                    } catch (SQLException ignored) {
                    }
                }
                return "ERROR EN TRANSACCION (ROLLBACK ejecutado): " + e.getMessage();
            } finally {
                if (conn != null) {
                    try {
                        conn.setAutoCommit(true);
                        conn.close();
                    } catch (SQLException ignored) {
                    }
                }
            }
        }
    }
}