package steganography.core;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Singleton configuration holder.
 * Persists settings to config.properties in the working directory.
 */
public class Config {

    private static final String CONFIG_FILE = "config.properties";
    private static Config instance;

    private String pythonExecutable;
    private String scriptsDirectory;

    private Config() {
        pythonExecutable = "python";
        scriptsDirectory = detectScriptsDir();
        load();
    }

    public static synchronized Config getInstance() {
        if (instance == null) instance = new Config();
        return instance;
    }

    // Auto-detect python scripts directory from common project and package layouts.
    private String detectScriptsDir() {
        List<File> candidates = new ArrayList<>();

        String userDir = System.getProperty("user.dir");
        if (userDir != null && !userDir.isBlank()) {
            File cwd = new File(userDir);
            candidates.add(new File(cwd, "python"));
            candidates.add(new File(cwd, ".." + File.separator + "python"));
            candidates.add(new File(cwd, ".." + File.separator + ".." + File.separator + "python"));
        }

        String appPath = System.getProperty("jpackage.app-path");
        if (appPath != null && !appPath.isBlank()) {
            File launcher = new File(appPath).getAbsoluteFile();
            File launcherDir = launcher.getParentFile();
            if (launcherDir != null) {
                candidates.add(new File(launcherDir, "python"));
                candidates.add(new File(launcherDir, ".." + File.separator + "python"));
            }
        }

        File classDir = resolveClassDirectory();
        if (classDir != null) {
            candidates.add(new File(classDir, "python"));
            candidates.add(new File(classDir, ".." + File.separator + "python"));
            candidates.add(new File(classDir, ".." + File.separator + ".." + File.separator + "python"));
        }

        candidates.add(new File("../python"));

        for (File candidate : candidates) {
            if (containsScripts(candidate)) {
                return candidate.getAbsolutePath();
            }
        }

        // Final fallback keeps behavior predictable even if scripts are missing.
        return new File("python").getAbsolutePath();
    }

    private static boolean containsScripts(File dir) {
        if (dir == null || !dir.isDirectory()) return false;
        return new File(dir, "sender.py").isFile() || new File(dir, "receiver.py").isFile();
    }

    private static File resolveClassDirectory() {
        try {
            File location = new File(Config.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            if (location.isFile()) {
                return location.getParentFile();
            }
            return location;
        } catch (URISyntaxException | SecurityException ignored) {
            return null;
        }
    }

    // Persistence
    private void load() {
        File f = new File(CONFIG_FILE);
        if (!f.exists()) return;
        Properties p = new Properties();
        try (FileInputStream fis = new FileInputStream(f)) {
            p.load(fis);
            if (p.containsKey("python")) pythonExecutable = p.getProperty("python");
            if (p.containsKey("scripts")) {
                String loadedScripts = p.getProperty("scripts");
                if (loadedScripts != null && !loadedScripts.isBlank() && containsScripts(new File(loadedScripts))) {
                    scriptsDirectory = loadedScripts;
                }
            }
        } catch (IOException ignored) {
        }

        if (!containsScripts(new File(scriptsDirectory))) {
            scriptsDirectory = detectScriptsDir();
        }
    }

    public void save() {
        Properties p = new Properties();
        p.setProperty("python", pythonExecutable);
        p.setProperty("scripts", scriptsDirectory);
        try (FileOutputStream fos = new FileOutputStream(CONFIG_FILE)) {
            p.store(fos, "PQ-Steg configuration");
        } catch (IOException ignored) {
        }
    }

    // Getters / setters
    public String getPythonExecutable()          { return pythonExecutable; }
    public void   setPythonExecutable(String v)  { pythonExecutable = v; }
    public String getScriptsDirectory()          { return scriptsDirectory; }
    public void   setScriptsDirectory(String v)  { scriptsDirectory = v; }
}
