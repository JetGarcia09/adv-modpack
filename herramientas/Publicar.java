import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Herramienta del modpack A.D.V III (packwiz para Prism Launcher). Se ejecuta con "java Publicar.java <modo>"
 * desde la carpeta del pack (lo hacen PUBLICAR.bat y CREAR_INSTANCIA.bat):
 *   publicar   copia los .jar de A.D.V más nuevos, rehace index.toml y pack.toml (versión con fecha y hora)
 *   instancia  crea «A.D.V III (Prism).zip» (para importar en Prism) junto a la carpeta del pack
 * Ajustes en herramientas/ajustes.properties (se crea y se pregunta lo que falte).
 */
public class Publicar {

    static final List<String> ADV = List.of("advcore", "advhearts", "advlog", "advquest", "advstuff", "advmap", "advarmor", "advbank", "advnpc", "advunload");
    static final Pattern ADV_JAR = Pattern.compile("^(" + String.join("|", ADV) + ")-[^/\\\\]*\\.jar$");

    static Path root;
    static Properties cfg = new Properties();
    static Path cfgFile;

    public static void main(String[] args) throws Exception {
        root = Paths.get("").toAbsolutePath();
        if (!Files.exists(root.resolve("herramientas")) || !Files.exists(root.resolve("mods"))) {
            fail("Esto se ejecuta desde la carpeta del pack (la que tiene mods y herramientas).");
        }
        cfgFile = root.resolve("herramientas/ajustes.properties");
        if (Files.exists(cfgFile)) try (Reader r = Files.newBufferedReader(cfgFile, StandardCharsets.UTF_8)) { cfg.load(r); }
        def("nombre", "A.D.V III");
        def("autor", "Dairon");
        def("minecraft", "1.21.1");
        def("neoforge", "21.1.267");
        def("memoria_mb", "6144");
        def("origen_mods", "..\\ADV_III_modpack\\mods");
        saveCfg();
        String mode = args.length > 0 ? args[0] : "publicar";
        if (mode.equals("instancia")) instance();
        else publish();
    }

    static void def(String k, String v) {
        if (cfg.getProperty(k, "").isBlank()) cfg.setProperty(k, v);
    }

    static void saveCfg() throws IOException {
        try (Writer w = Files.newBufferedWriter(cfgFile, StandardCharsets.UTF_8)) {
            cfg.store(w, "Ajustes del modpack A.D.V III (puedes editarlos)");
        }
    }

    static void fail(String msg) {
        System.out.println();
        System.out.println("*** ERROR: " + msg);
        System.exit(1);
    }

    // ───────────────────────── publicar

    static void publish() throws Exception {
        // 1. los .jar de A.D.V más nuevos
        Path src = root.resolve(cfg.getProperty("origen_mods")).normalize();
        if (!Files.isDirectory(src)) fail("No encuentro la carpeta de los mods compilados: " + src
                + "\n    (compila antes con compilar_modpack.bat, o cambia origen_mods en herramientas\\ajustes.properties)");
        Map<String, Path> found = new TreeMap<>();
        try (Stream<Path> s = Files.list(src)) {
            for (Path p : (Iterable<Path>) s::iterator) {
                String n = p.getFileName().toString();
                var m = ADV_JAR.matcher(n);
                if (!m.matches() || n.contains("-sources") || n.contains("-javadoc")) continue;
                String id = m.group(1);
                // si hubiera dos versiones del mismo mod, la más reciente
                if (!found.containsKey(id) || Files.getLastModifiedTime(p).compareTo(Files.getLastModifiedTime(found.get(id))) > 0) found.put(id, p);
            }
        }
        List<String> missing = new ArrayList<>();
        for (String id : ADV) if (!found.containsKey(id)) missing.add(id);
        if (!missing.isEmpty()) fail("Faltan los .jar de: " + String.join(", ", missing) + "\n    en " + src + "  (compila con compilar_modpack.bat)");
        Path mods = root.resolve("mods");
        try (Stream<Path> s = Files.list(mods)) {
            for (Path p : (Iterable<Path>) s::iterator) if (ADV_JAR.matcher(p.getFileName().toString()).matches()) Files.delete(p);
        }
        System.out.println("Mods de A.D.V:");
        for (Path p : found.values()) {
            Files.copy(p, mods.resolve(p.getFileName()), StandardCopyOption.REPLACE_EXISTING);
            System.out.println("  + " + p.getFileName());
        }

        // 2. index.toml
        List<Path> files = new ArrayList<>();
        try (Stream<Path> s = Files.walk(root)) {
            s.filter(Files::isRegularFile).forEach(files::add);
        }
        StringBuilder idx = new StringBuilder("hash-format = \"sha256\"\n");
        List<String> rels = new ArrayList<>();
        for (Path p : files) {
            String rel = root.relativize(p).toString().replace('\\', '/');
            if (excluded(rel)) continue;
            rels.add(rel);
        }
        Collections.sort(rels);
        for (String rel : rels) {
            idx.append("\n[[files]]\n");
            idx.append("file = ").append(q(rel)).append('\n');
            idx.append("hash = ").append(q(sha256(root.resolve(rel)))).append('\n');
            if (rel.endsWith(".pw.toml")) idx.append("metafile = true\n");
            // configuración: solo se pone la primera vez (no pisa los ajustes de cada jugador)
            if (rel.startsWith("config/") || rel.equals("options.txt")) idx.append("preserve = true\n");
        }
        write(root.resolve("index.toml"), idx.toString());

        // 3. pack.toml (versión = fecha y hora)
        String version = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy.MM.dd-HHmm"));
        String pack = "name = " + q(cfg.getProperty("nombre")) + "\n"
                + "author = " + q(cfg.getProperty("autor")) + "\n"
                + "version = " + q(version) + "\n"
                + "pack-format = \"packwiz:1.1.0\"\n\n"
                + "[index]\nfile = \"index.toml\"\nhash-format = \"sha256\"\nhash = " + q(sha256(root.resolve("index.toml"))) + "\n\n"
                + "[versions]\nminecraft = " + q(cfg.getProperty("minecraft")) + "\nneoforge = " + q(cfg.getProperty("neoforge")) + "\n";
        write(root.resolve("pack.toml"), pack);

        System.out.println();
        System.out.println("Listo: " + rels.size() + " archivos en el pack, version " + version + ".");
        System.out.println("Ahora en GitHub Desktop: escribe un resumen abajo a la izquierda, pulsa Commit to main y luego Push origin.");
        System.out.println("Los jugadores lo reciben la proxima vez que abran el juego (GitHub tarda 1-5 minutos en publicarlo).");
    }

    /** Lo que NO va en el pack (herramientas, git, scripts…). */
    static boolean excluded(String rel) {
        String low = rel.toLowerCase(Locale.ROOT);
        return low.equals("pack.toml") || low.equals("index.toml") || low.startsWith("herramientas/") || low.startsWith(".git")
                || low.equals(".nojekyll") || low.endsWith(".bat") || low.endsWith(".md") || low.endsWith(".zip")
                || low.contains("/.") || low.startsWith("desktop.ini") || low.endsWith("/desktop.ini") || low.endsWith("thumbs.db");
    }

    // ───────────────────────── instancia de Prism

    static void instance() throws Exception {
        String url = cfg.getProperty("url", "").trim();
        if (url.isEmpty() || !url.startsWith("https://")) {
            BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
            System.out.print("Tu usuario de GitHub (tal cual, p. ej. dairon243): ");
            String user = in.readLine();
            System.out.print("Nombre del repositorio [adv-modpack]: ");
            String repo = in.readLine();
            if (user == null || user.isBlank()) fail("Falta el usuario de GitHub.");
            if (repo == null || repo.isBlank()) repo = "adv-modpack";
            url = "https://" + user.trim().toLowerCase(Locale.ROOT) + ".github.io/" + repo.trim() + "/pack.toml";
            cfg.setProperty("url", url);
            saveCfg();
        }
        Path jar = root.resolve("herramientas/packwiz-installer-bootstrap.jar");
        if (!Files.exists(jar)) fail("Falta herramientas\\packwiz-installer-bootstrap.jar");
        String name = cfg.getProperty("nombre");
        String mem = cfg.getProperty("memoria_mb");
        String icfg = "InstanceType=OneSix\n"
                + "name=" + name + "\n"
                + "OverrideCommands=true\n"
                + "PreLaunchCommand=\"$INST_JAVA\" -jar packwiz-installer-bootstrap.jar " + url + "\n"
                + "OverrideMemory=true\n"
                + "MinMemAlloc=2048\n"
                + "MaxMemAlloc=" + mem + "\n";
        String mmc = "{\n  \"formatVersion\": 1,\n  \"components\": [\n"
                + "    { \"uid\": \"net.minecraft\", \"version\": \"" + cfg.getProperty("minecraft") + "\", \"important\": true },\n"
                + "    { \"uid\": \"net.neoforged\", \"version\": \"" + cfg.getProperty("neoforge") + "\" }\n  ]\n}\n";
        Path out = root.getParent().resolve(name + " (Prism).zip");
        try (ZipOutputStream z = new ZipOutputStream(Files.newOutputStream(out))) {
            put(z, "instance.cfg", icfg.getBytes(StandardCharsets.UTF_8));
            put(z, "mmc-pack.json", mmc.getBytes(StandardCharsets.UTF_8));
            put(z, "minecraft/packwiz-installer-bootstrap.jar", Files.readAllBytes(jar));
            Path icon = root.resolve("herramientas/icono.png");
            if (Files.exists(icon)) put(z, "icon.png", Files.readAllBytes(icon));
        }
        System.out.println();
        System.out.println("Listo: " + out);
        System.out.println("El pack se descarga de: " + url);
        System.out.println("Comprueba que esa direccion abre en el navegador (debe mostrar el texto de pack.toml).");
        System.out.println("Ese .zip es el que les das a los jugadores (solo una vez).");
    }

    static void put(ZipOutputStream z, String name, byte[] data) throws IOException {
        z.putNextEntry(new ZipEntry(name));
        z.write(data);
        z.closeEntry();
    }

    // ───────────────────────── util

    static String q(String s) {
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    static void write(Path p, String s) throws IOException {
        Files.write(p, s.getBytes(StandardCharsets.UTF_8));
    }

    static String sha256(Path p) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        try (InputStream in = Files.newInputStream(p)) {
            byte[] b = new byte[65536];
            int n;
            while ((n = in.read(b)) > 0) md.update(b, 0, n);
        }
        StringBuilder sb = new StringBuilder();
        for (byte x : md.digest()) sb.append(String.format("%02x", x));
        return sb.toString();
    }
}
