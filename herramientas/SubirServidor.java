import java.io.ByteArrayOutputStream;
import java.io.Console;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Scanner;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * A.D.V III — sube SOLO tus mods de A.D.V (adv*.jar de la carpeta mods del pack) al servidor de DatHost.
 *
 * Qué hace (y nada más):
 *   1. Mira qué hay en la carpeta mods del servidor.
 *   2. Por cada mod tuyo (advcore, advstuff…): si el servidor ya tiene ese mismo archivo, no hace nada; si no, sube el
 *      nuevo y después borra las versiones viejas de ESE mod (p. ej. sube advcore-1.12.1.jar y borra advcore-1.12.0.jar).
 *   3. Si subió algo, pregunta si reinicia el servidor (los mods nuevos solo cargan al reiniciar).
 * No toca config/, el mundo, server.properties ni los demás mods del servidor.
 *
 * Datos en herramientas/servidor.properties (se crea la primera vez; NO se sube a GitHub). La contraseña de DatHost
 * no se guarda: se pide cada vez.
 */
public class SubirServidor {

    static final String API = "https://dathost.net/api/0.1/game-servers/";
    static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(20)).build();
    static String auth;
    static String server;
    static String modsDir;
    static final Scanner IN = new Scanner(System.in, StandardCharsets.UTF_8);

    public static void main(String[] args) throws Exception {
        Path root = Path.of("").toAbsolutePath();
        Path cfgFile = root.resolve("herramientas/servidor.properties");
        Properties cfg = new Properties();
        if (Files.exists(cfgFile)) try (var r = Files.newBufferedReader(cfgFile, StandardCharsets.UTF_8)) { cfg.load(r); }

        String mail = ask(cfg, "correo", "Correo de tu cuenta de DatHost");
        server = ask(cfg, "servidor_id", "ID del servidor (en DatHost: abre el servidor; es lo que va despues de /servers/ en la direccion)");
        modsDir = cfg.getProperty("carpeta_mods", "mods").replace('\\', '/').replaceAll("/+$", "");
        cfg.setProperty("carpeta_mods", modsDir);
        try (var w = Files.newBufferedWriter(cfgFile, StandardCharsets.UTF_8)) {
            cfg.store(w, "A.D.V III - datos del servidor de DatHost (NO subir a GitHub; la contrasena no se guarda)");
        }

        String pass;
        Console con = System.console();
        if (con != null) pass = new String(con.readPassword("Contrasena de DatHost (no se ve al escribir): "));
        else { System.out.print("Contrasena de DatHost: "); pass = IN.nextLine(); }
        auth = "Basic " + Base64.getEncoder().encodeToString((mail + ":" + pass).getBytes(StandardCharsets.UTF_8));

        // mods tuyos del pack
        List<Path> local = new ArrayList<>();
        try (Stream<Path> s = Files.list(root.resolve("mods"))) {
            s.filter(p -> { String n = p.getFileName().toString().toLowerCase(); return n.startsWith("adv") && n.endsWith(".jar"); })
                    .sorted().forEach(local::add);
        }
        if (local.isEmpty()) fail("No hay adv*.jar en la carpeta mods del pack. Ejecuta antes PUBLICAR.bat.");

        // lo que hay en el servidor
        System.out.println();
        System.out.println("Revisando la carpeta " + modsDir + " del servidor...");
        Map<String, Long> remote = listMods();

        int up = 0, del = 0;
        for (Path jar : local) {
            String name = jar.getFileName().toString();
            String id = modId(name);
            long size = Files.size(jar);
            Long rs = remote.get(name);
            if (rs != null && (rs < 0 || rs == size)) {
                System.out.println("  = " + name + " (ya estaba)");
            } else {
                System.out.printf("  ^ subiendo %s (%.1f MB)...%n", name, size / 1048576.0);
                upload(modsDir + "/" + name, jar);
                up++;
            }
            for (String other : remote.keySet()) {
                if (other.equals(name) || !modId(other).equals(id)) continue;
                System.out.println("  x borrando version vieja " + other);
                delete(modsDir + "/" + other);
                del++;
            }
        }
        System.out.println();
        System.out.println("Listo: " + up + " mods subidos, " + del + " versiones viejas borradas.");
        if (up == 0 && del == 0) { System.out.println("El servidor ya tenia todo al dia."); return; }

        System.out.print("Reiniciar el servidor ahora para que cargue los mods? (S/N): ");
        String a = IN.hasNextLine() ? IN.nextLine().trim() : "n";
        if (a.equalsIgnoreCase("s") || a.equalsIgnoreCase("si")) {
            System.out.println("Deteniendo el servidor...");
            post(API + server + "/stop");
            Thread.sleep(15_000);
            System.out.println("Encendiendo el servidor...");
            post(API + server + "/start");
            System.out.println("Hecho. Tarda un par de minutos en estar listo.");
        } else {
            System.out.println("No se reinicio. Los mods nuevos cargaran la proxima vez que reinicies el servidor.");
        }
    }

    /** «advcore-1.12.1.jar» → «advcore». */
    static String modId(String file) {
        String n = file.toLowerCase();
        int i = n.indexOf('-');
        return i > 0 ? n.substring(0, i) : n.replace(".jar", "");
    }

    static String ask(Properties cfg, String key, String q) {
        String v = cfg.getProperty(key, "").trim();
        if (!v.isEmpty()) return v;
        System.out.print(q + ": ");
        v = IN.nextLine().trim();
        if (v.isEmpty()) fail("Falta " + key + ".");
        cfg.setProperty(key, v);
        return v;
    }

    /** adv*.jar que hay en la carpeta mods del servidor → tamaño (−1 si la API no lo da). */
    static Map<String, Long> listMods() throws Exception {
        String url = API + server + "/files?max_depth=1&hide_default_files=false&path=" + URLEncoder.encode(modsDir + "/", StandardCharsets.UTF_8);
        HttpResponse<String> r = HTTP.send(base(url).GET().build(), HttpResponse.BodyHandlers.ofString());
        check(r, "listar los archivos del servidor");
        Map<String, Long> out = new HashMap<>();
        // cada archivo viene como {"path": "...", "size": N, ...}
        Matcher m = Pattern.compile("\\{[^{}]*\"path\"\\s*:\\s*\"([^\"]+)\"[^{}]*}").matcher(r.body());
        while (m.find()) {
            String obj = m.group(0), path = m.group(1).replace("\\/", "/");
            String name = path.substring(path.lastIndexOf('/') + 1);
            String low = name.toLowerCase();
            if (!low.startsWith("adv") || !low.endsWith(".jar")) continue;
            Matcher s = Pattern.compile("\"size\"\\s*:\\s*(\\d+)").matcher(obj);
            out.put(name, s.find() ? Long.parseLong(s.group(1)) : -1L);
        }
        return out;
    }

    static void upload(String path, Path file) throws Exception {
        String boundary = "----advpack" + System.nanoTime();
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        body.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"" + file.getFileName()
                + "\"\r\nContent-Type: application/java-archive\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        try (InputStream in = Files.newInputStream(file)) { in.transferTo(body); }
        body.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        HttpRequest req = base(API + server + "/files/" + encPath(path)).timeout(Duration.ofMinutes(10))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray())).build();
        check(HTTP.send(req, HttpResponse.BodyHandlers.ofString()), "subir " + path);
    }

    static void delete(String path) throws Exception {
        check(HTTP.send(base(API + server + "/files/" + encPath(path)).DELETE().build(), HttpResponse.BodyHandlers.ofString()), "borrar " + path);
    }

    static void post(String url) throws Exception {
        check(HTTP.send(base(url).POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString()), url);
    }

    static HttpRequest.Builder base(String url) {
        return HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofMinutes(2)).header("Authorization", auth);
    }

    static String encPath(String p) {
        StringBuilder sb = new StringBuilder();
        for (String part : p.split("/")) {
            if (sb.length() > 0) sb.append('/');
            sb.append(URLEncoder.encode(part, StandardCharsets.UTF_8).replace("+", "%20"));
        }
        return sb.toString();
    }

    static void check(HttpResponse<String> r, String what) {
        int c = r.statusCode();
        if (c / 100 == 2) return;
        String hint = switch (c) {
            case 401, 403 -> "correo o contrasena de DatHost incorrectos";
            case 404 -> "no encuentro el servidor o la ruta (revisa servidor_id y carpeta_mods en herramientas\\servidor.properties)";
            case 507 -> "el servidor no tiene espacio";
            default -> "respuesta " + c + ": " + r.body();
        };
        fail("No se pudo " + what + ": " + hint);
    }

    static void fail(String msg) {
        System.out.println();
        System.out.println("*** " + msg + " ***");
        System.exit(1);
    }
}
