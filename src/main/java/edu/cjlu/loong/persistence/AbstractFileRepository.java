package edu.cjlu.loong.persistence;

import edu.cjlu.loong.model.RestaurantState;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

/** Template Method: safe file lifecycle is shared; subclasses choose the text codec. */
public abstract class AbstractFileRepository implements RestaurantRepository {
    private final Path path;
    protected AbstractFileRepository(Path path) { this.path = path.toAbsolutePath().normalize(); }
    protected abstract RestaurantState decode(String text) throws IOException;
    protected abstract String encode(RestaurantState state) throws IOException;
    @Override public final RestaurantState load() throws IOException {
        // notExists distinguishes an absent file from an inaccessible file.
        if (Files.notExists(path)) { var initial = RestaurantState.initial(); save(initial); return initial; }
        if (Files.size(path) > 32L * 1024 * 1024) throw new IOException("Data file exceeds 32 MB.");
        try { return decode(Files.readString(path, StandardCharsets.UTF_8)); }
        catch (IllegalArgumentException | NullPointerException ex) { throw new IOException("Invalid restaurant data: " + ex.getMessage(), ex); }
    }
    @Override public final void save(RestaurantState state) throws IOException {
        String content = encode(state);
        if (content.getBytes(StandardCharsets.UTF_8).length > 32L * 1024 * 1024) throw new IOException("Data file exceeds 32 MB.");
        Files.createDirectories(path.getParent());
        Path temporary = Files.createTempFile(path.getParent(), "loong-", ".tmp");
        try {
            Files.writeString(temporary, content, StandardCharsets.UTF_8);
            try { Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException ex) { Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(temporary); }
    }
}
