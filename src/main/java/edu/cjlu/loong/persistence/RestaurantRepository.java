package edu.cjlu.loong.persistence;
import edu.cjlu.loong.model.RestaurantState;
import java.io.IOException;
/** Snapshot storage contract (single process per data source).
 * load returns a valid immutable state, or initial state for a new source; never null.
 * Existing malformed data must be reported as IOException, never silently reset.
 * After successful save, load returns an equivalent state. I/O failure is reported,
 * never reported as success. Callers publish their in-memory snapshot only after save.
 * Implementations may report IOException for unavailable storage or capacity limits.
 */
public interface RestaurantRepository {
    RestaurantState load() throws IOException;
    void save(RestaurantState state) throws IOException;
}
