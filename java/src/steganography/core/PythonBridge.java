package steganography.core;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;
import java.util.function.Consumer;

/**
 * Executes Python CLI scripts via ProcessBuilder and parses their structured
 * output.
 *
 * Output protocol expected from Python scripts:
 * INFO:<text> - progress message forwarded to progressCallback
 * ERROR:<text> - error description
 * DATA:<key>=<val> - structured result key-value pair
 * MESSAGE:<text> - recovered plaintext message
 * STATUS:success - terminal success marker
 */
public class PythonBridge {

    /** Result of a Python script execution. */
    public static class ExecutionResult {
        public final boolean success;
        public final List<String> infoLines;
        public final Map<String, String> data;
        public final String message; // from MESSAGE: line
        public final String error;

        public ExecutionResult(boolean success, List<String> infoLines,
                Map<String, String> data, String message, String error) {
            this.success = success;
            this.infoLines = Collections.unmodifiableList(infoLines);
            this.data = Collections.unmodifiableMap(data);
            this.message = message;
            this.error = error;
        }
    }

    /**
     * Run {@code scriptName} with {@code args}.
     *
     * @param scriptName       Filename of the Python script (e.g. "sender.py")
     * @param args             Additional command-line arguments
     * @param progressCallback Receives every INFO/ERROR line as it arrives; may be
     *                         null
     * @return ExecutionResult after process terminates
     */
    public static ExecutionResult runScript(String scriptName, String[] args,
            Consumer<String> progressCallback)
            throws IOException, InterruptedException {

        Config cfg = Config.getInstance();
        File bundledExe = resolveBundledExecutable(scriptName);

        List<String> cmd = new ArrayList<>();
        File workingDir;
        if (bundledExe != null) {
            // Bundled executable mode: no Python runtime required on end-user machine.
            cmd.add(bundledExe.getAbsolutePath());
            workingDir = bundledExe.getParentFile();
        } else {
            File scriptFile = resolveScriptFile(cfg, scriptName);
            cmd.add(cfg.getPythonExecutable());
            cmd.add(scriptFile.getAbsolutePath());
            workingDir = scriptFile.getParentFile();
        }
        Collections.addAll(cmd, args);

        ProcessBuilder pb = new ProcessBuilder(cmd);
        if (workingDir != null && workingDir.isDirectory()) {
            pb.directory(workingDir);
        }
        pb.redirectErrorStream(true); // merge stderr -> stdout

        Process process = pb.start();

        List<String> infoLines = new ArrayList<>();
        Map<String, String> data = new LinkedHashMap<>();
        StringBuilder msgBuf = new StringBuilder();
        StringBuilder errBuf = new StringBuilder();
        boolean[] success = { false };

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("INFO:")) {
                    String info = line.substring(5);
                    infoLines.add(info);
                    if (progressCallback != null) progressCallback.accept("[INFO] " + info);

                } else if (line.startsWith("ERROR:")) {
                    String err = line.substring(6);
                    errBuf.append(err);
                    if (progressCallback != null) progressCallback.accept("[ERROR] " + err);

                } else if (line.startsWith("DATA:")) {
                    String kv = line.substring(5);
                    int eq = kv.indexOf('=');
                    if (eq > 0) data.put(kv.substring(0, eq), kv.substring(eq + 1));

                } else if (line.startsWith("MESSAGE:")) {
                    msgBuf.append(line.substring(8));

                } else if (line.startsWith("STATUS:success")) {
                    success[0] = true;
                    if (progressCallback != null) progressCallback.accept("[SUCCESS] Operation completed.");

                } else {
                    // Untagged lines (e.g. Python tracebacks) -> treat as info
                    if (progressCallback != null && !line.isBlank()) progressCallback.accept(line);
                }
            }
        }

        process.waitFor();

        return new ExecutionResult(
                success[0], infoLines, data,
                msgBuf.toString(),
                errBuf.length() > 0 ? errBuf.toString() : null);
    }

    private static File resolveBundledExecutable(String scriptName) {
        String exeName = toExeBaseName(scriptName) + ".exe";
        List<File> candidates = new ArrayList<>();

        String userDir = System.getProperty("user.dir");
        if (userDir != null && !userDir.isBlank()) {
            addEngineCandidates(candidates, new File(userDir), exeName);
        }

        String appPath = System.getProperty("jpackage.app-path");
        if (appPath != null && !appPath.isBlank()) {
            File launcher = new File(appPath).getAbsoluteFile();
            File launcherDir = launcher.getParentFile();
            if (launcherDir != null) {
                addEngineCandidates(candidates, launcherDir, exeName);
            }
        }

        File classDir = resolveClassDirectory();
        if (classDir != null) {
            addEngineCandidates(candidates, classDir, exeName);
            File parent = classDir.getParentFile();
            if (parent != null) {
                addEngineCandidates(candidates, parent, exeName);
            }
        }

        for (File candidate : candidates) {
            if (candidate.isFile()) {
                return candidate;
            }
        }
        return null;
    }

    private static void addEngineCandidates(List<File> candidates, File baseDir, String exeName) {
        if (baseDir == null) return;
        candidates.add(new File(new File(baseDir, "engine"), exeName));
        candidates.add(new File(new File(new File(baseDir, "app"), "engine"), exeName));
    }

    private static File resolveScriptFile(Config cfg, String scriptName) throws FileNotFoundException {
        List<File> candidates = new ArrayList<>();

        candidates.add(new File(cfg.getScriptsDirectory(), scriptName));

        String userDir = System.getProperty("user.dir");
        if (userDir != null && !userDir.isBlank()) {
            File cwd = new File(userDir);
            candidates.add(new File(new File(cwd, "python"), scriptName));
            candidates.add(new File(new File(cwd, ".." + File.separator + "python"), scriptName));
            candidates.add(new File(new File(cwd, ".." + File.separator + ".." + File.separator + "python"), scriptName));
        }

        File classDir = resolveClassDirectory();
        if (classDir != null) {
            candidates.add(new File(new File(classDir, "python"), scriptName));
            candidates.add(new File(new File(classDir, ".." + File.separator + "python"), scriptName));
            candidates.add(new File(new File(classDir, ".." + File.separator + ".." + File.separator + "python"), scriptName));
        }

        for (File candidate : candidates) {
            if (candidate.isFile()) {
                return candidate;
            }
        }

        throw new FileNotFoundException(
                "Could not locate script '" + scriptName + "'. Checked: " + joinPaths(candidates));
    }

    private static String joinPaths(List<File> paths) {
        StringJoiner joiner = new StringJoiner("; ");
        for (File path : paths) {
            joiner.add(path.getAbsolutePath());
        }
        return joiner.toString();
    }

    private static File resolveClassDirectory() {
        try {
            File location = new File(PythonBridge.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            if (location.isFile()) {
                return location.getParentFile();
            }
            return location;
        } catch (URISyntaxException | SecurityException ignored) {
            return null;
        }
    }

    private static String toExeBaseName(String scriptName) {
        String lower = scriptName.toLowerCase(Locale.ROOT);
        if (lower.contains("sender")) return "pqsteg_sender";
        if (lower.contains("receiver")) return "pqsteg_receiver";

        int dot = scriptName.lastIndexOf('.');
        if (dot > 0) return scriptName.substring(0, dot);
        return scriptName;
    }
}
