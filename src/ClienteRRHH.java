import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;

public class ClienteRRHH {
    private static final String IP_SERVIDOR = "127.0.0.1";
    private static final int PUERTO = 59420;

    public static void main(String[] args) {
        try (
                Socket socket = new Socket(IP_SERVIDOR, PUERTO);
                PrintWriter salida = new PrintWriter(socket.getOutputStream(), true);
                BufferedReader entrada = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                BufferedReader teclado = new BufferedReader(new InputStreamReader(System.in))
        ) {
            System.out.println("Conectado al servidor RRHH (" + IP_SERVIDOR + ":" + PUERTO + ")");

            while (true) {
                System.out.println("\n--- OPERACIONES RRHH ---");
                System.out.println("1. Insert (Insertar empleado)");
                System.out.println("2. Update (Actualizar empleado)");
                System.out.println("3. Select (Consultar empleado)");
                System.out.println("4. Delete (Retirar empleado a historico y marcar BORRADO)");
                System.out.println("5. Cambiar direccion y ciudad de un empleado");
                System.out.println("6. Crear estructura completa (Pais -> Empleado)");
                System.out.println("7. Salir");
                System.out.print("Seleccione una opcion: ");
                String opcion = teclado.readLine();

                if (opcion == null || opcion.equals("7")) {
                    salida.println("SALIR");
                    entrada.readLine();
                    System.out.println("Sesion finalizada.");
                    break;
                }

                String peticion = construirPeticion(opcion.trim(), teclado);
                if (peticion == null) {
                    System.out.println("Opcion no valida.");
                    continue;
                }

                salida.println(peticion);

                // Leer y mostrar en consola del cliente unicamente la respuesta del servidor
                System.out.println("\n--- RESPUESTA DEL SERVIDOR ---");
                String linea;
                while ((linea = entrada.readLine()) != null) {
                    if ("FIN_RESPUESTA".equals(linea)) {
                        break;
                    }
                    System.out.println(linea);
                }
            }
        } catch (IOException e) {
            System.out.println("Error de comunicacion con el servidor: " + e.getMessage());
        }
    }

    private static String construirPeticion(String opcion, BufferedReader teclado) throws IOException {
        switch (opcion) {
            case "1": {
                System.out.print("ID empleado (ej. E06): ");
                String id = teclado.readLine();
                System.out.print("Primer nombre: ");
                String pNombre = teclado.readLine();
                System.out.print("Segundo nombre (opcional): ");
                String sNombre = teclado.readLine();
                System.out.print("Email: ");
                String email = teclado.readLine();
                System.out.print("Fecha nacimiento (YYYY-MM-DD): ");
                String fechaNac = teclado.readLine();
                System.out.print("Sueldo (entero): ");
                String sueldo = teclado.readLine();
                System.out.print("Comision (ej. 0.05): ");
                String comision = teclado.readLine();
                System.out.print("Cargo ID (ej. CG02): ");
                String cargoId = teclado.readLine();
                System.out.print("Departamento ID (ej. D02): ");
                String dptoId = teclado.readLine();
                System.out.print("Gerente ID (ej. E01 o vacio): ");
                String gerenteId = teclado.readLine();

                return String.join("|", "INSERT", id, pNombre, sNombre, email, fechaNac, sueldo, comision, cargoId, dptoId, gerenteId);
            }
            case "2": {
                System.out.print("ID empleado a actualizar: ");
                String id = teclado.readLine();
                System.out.print("Nuevo sueldo: ");
                String sueldo = teclado.readLine();
                System.out.print("Nuevo Cargo ID: ");
                String cargoId = teclado.readLine();
                System.out.print("Nuevo Departamento ID: ");
                String dptoId = teclado.readLine();

                return String.join("|", "UPDATE", id, sueldo, cargoId, dptoId);
            }
            case "3": {
                System.out.print("ID empleado a consultar: ");
                String id = teclado.readLine();
                return "SELECT|" + id;
            }
            case "4": {
                System.out.print("ID empleado a retirar: ");
                String emplId = teclado.readLine();
                System.out.print("ID nuevo registro historico (ej. H06): ");
                String histId = teclado.readLine();
                return String.join("|", "DELETE", emplId, histId);
            }
            case "5": {
                System.out.print("ID empleado: ");
                String emplId = teclado.readLine();
                System.out.print("ID Pais existente (ej. PA06): ");
                String paisId = teclado.readLine();
                System.out.print("ID Ciudad (ej. CI07): ");
                String ciudId = teclado.readLine();
                System.out.print("Nombre Ciudad: ");
                String ciudNombre = teclado.readLine();
                System.out.print("ID nueva localizacion (ej. L07): ");
                String localizId = teclado.readLine();
                System.out.print("Nueva direccion: ");
                String nuevaDireccion = teclado.readLine();


                return String.join("|", "CAMBIO_UBICACION", emplId, paisId, ciudId, ciudNombre,
                        localizId, nuevaDireccion);
            }
            case "6": {
                System.out.print("ID Pais (ej. PA06): ");
                String paisId = teclado.readLine();
                System.out.print("Nombre Pais: ");
                String paisNom = teclado.readLine();
                System.out.print("ID Ciudad (ej. CI06): ");
                String ciudId = teclado.readLine();
                System.out.print("Nombre Ciudad: ");
                String ciudNom = teclado.readLine();
                System.out.print("ID Localizacion (ej. L06): ");
                String locId = teclado.readLine();
                System.out.print("Direccion: ");
                String dir = teclado.readLine();
                System.out.print("ID Departamento (ej. D06): ");
                String dptoId = teclado.readLine();
                System.out.print("Nombre Departamento: ");
                String dptoNom = teclado.readLine();
                System.out.print("ID Cargo (ej. CG06): ");
                String cargoId = teclado.readLine();
                System.out.print("Nombre Cargo: ");
                String cargoNom = teclado.readLine();
                System.out.print("Sueldo Minimo: ");
                String sMin = teclado.readLine();
                System.out.print("Sueldo Maximo: ");
                String sMax = teclado.readLine();
                System.out.print("ID Empleado (ej. E06): ");
                String emplId = teclado.readLine();
                System.out.print("Primer Nombre: ");
                String pNom = teclado.readLine();
                System.out.print("Segundo Nombre (opcional): ");
                String sNom = teclado.readLine();
                System.out.print("Email: ");
                String email = teclado.readLine();
                System.out.print("Fecha Nacimiento (YYYY-MM-DD): ");
                String fNac = teclado.readLine();
                System.out.print("Sueldo Empleado: ");
                String sueldo = teclado.readLine();
                System.out.print("Comision (ej. 0.05): ");
                String com = teclado.readLine();

                return String.join("|", "CREAR_TODO", paisId, paisNom, ciudId, ciudNom, locId, dir,
                        dptoId, dptoNom, cargoId, cargoNom, sMin, sMax, emplId, pNom, sNom, email, fNac, sueldo, com);
            }
            default:
                return null;
        }
    }
}