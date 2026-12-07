package com.drehverschluss.hudscope.config;

import com.drehverschluss.hudscope.Constants;
import com.drehverschluss.hudscope.platform.Services;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * One config file of Hudscope ({@code config/hudscope/<name>.json}): reads it, checks it with {@link ConfigReader} and
 * writes it back in its fixed form. Gson is used directly (own reader and writer, no HTML escaping in the comments).
 * <p>
 * A file that is not valid JSON is copied to {@code <name>.json.bak} and replaced by the defaults; so is a file with
 * values that had to be changed (the corrected file is written, the old one kept as backup).
 */
public final class JsonConfigFile {
    /** Lenient reader: comments in the file are accepted (and lost on the next write). */
    private static final Gson READER = new Gson();
    private static final Gson WRITER = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private final ConfigSpec spec;

    public JsonConfigFile(ConfigSpec spec) {
        this.spec = spec;
    }

    public ConfigSpec spec() {
        return spec;
    }

    public Path path() {
        return Services.PLATFORM.getConfigDir().resolve(Constants.MOD_ID).resolve(spec.fileName() + ".json");
    }

    /**
     * Result of {@link #load}.
     *
     * @param values   the values to use
     * @param warnings values of the user that were lost or changed (empty: the file was fine)
     * @param broken   what was wrong if the file was not valid JSON (then the defaults apply), else null
     * @param backup   file name of the backup if one was made, else null
     */
    public record Result(ConfigValues values, int warnings, String broken, String backup) {}

    /** Reads, checks and writes the file (only if its content changes). Logs every correction. */
    public synchronized Result load() {
        Path path = path();
        JsonObject raw = null;
        String text = null;
        String broken = null;
        if (Files.exists(path)) {
            try {
                text = Files.readString(path, StandardCharsets.UTF_8);
            } catch (IOException e) {
                broken = "cannot be read: " + e;
            }
            if (text != null && !text.isBlank()) {
                try {
                    JsonElement element = READER.fromJson(text, JsonElement.class);
                    if (element == null || !element.isJsonObject()) {
                        broken = "the file is not a JSON object ({ ... })";
                    } else {
                        raw = element.getAsJsonObject();
                    }
                } catch (RuntimeException e) {
                    broken = detail(e);
                }
            }
        }
        String backup = null;
        if (broken != null) {
            backup = backup(path);
            Constants.LOG.warn("Hudscope config: {} is not valid JSON ({}). {}; using and writing the defaults.",
                    spec.displayPath(), broken, backup != null ? "Kept the file as " + backup : "Could not back it up");
            text = null;
            raw = null;
        }
        boolean fresh = raw == null;
        ConfigReader.Result result = ConfigReader.read(spec, fresh ? new JsonObject() : raw, fresh);
        result.infos().forEach(line -> Constants.LOG.info("Hudscope config {}: {}", spec.displayPath(), line));
        result.warnings().forEach(line -> Constants.LOG.warn("Hudscope config {}: {}", spec.displayPath(), line));
        if (!result.warnings().isEmpty() && text != null) {
            backup = backup(path);
            if (backup != null) {
                Constants.LOG.warn("Hudscope config: kept the file as it was in {}", backup);
            }
        }
        String written = WRITER.toJson(result.json());
        if (!written.equals(text)) {
            try {
                write(path, written);
                if (fresh && broken == null) {
                    Constants.LOG.info("Hudscope config: created {} with the defaults", spec.displayPath());
                }
            } catch (IOException e) {
                Constants.LOG.error("Hudscope config: cannot write {}", path, e);
            }
        }
        return new Result(result.values(), result.warnings().size(), broken, backup);
    }

    /** Writes these values in the same form as {@link #load}. @return false: not possible (logged) */
    public synchronized boolean save(ConfigValues values) {
        Path path = path();
        try {
            write(path, WRITER.toJson(ConfigReader.toJson(values)));
            return true;
        } catch (IOException e) {
            Constants.LOG.error("Hudscope config: cannot write {}", path, e);
            return false;
        }
    }

    /** First line of the innermost message ("Unterminated object at line 3 column 5 path $.hud"). */
    static String detail(Throwable error) {
        String message = null;
        for (Throwable t = error; t != null; t = t.getCause()) {
            if (t.getMessage() != null) {
                message = t.getMessage();
            }
        }
        if (message == null) {
            return error.getClass().getSimpleName();
        }
        int newline = message.indexOf('\n');
        return (newline >= 0 ? message.substring(0, newline) : message).trim();
    }

    private static void write(Path path, String content) throws IOException {
        Files.createDirectories(path.getParent());
        Path temp = path.resolveSibling(path.getFileName() + ".tmp");
        Files.writeString(temp, content, StandardCharsets.UTF_8);
        try {
            Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /** Copies the file to {@code <name>.bak} (replacing an older backup). @return the backup's file name, null on failure */
    private static String backup(Path path) {
        Path backup = path.resolveSibling(path.getFileName() + ".bak");
        try {
            Files.copy(path, backup, StandardCopyOption.REPLACE_EXISTING);
            return backup.getFileName().toString();
        } catch (IOException e) {
            Constants.LOG.error("Hudscope config: cannot back up {}", path, e);
            return null;
        }
    }
}
