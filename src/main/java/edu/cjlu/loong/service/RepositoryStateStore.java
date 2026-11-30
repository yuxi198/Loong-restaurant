package edu.cjlu.loong.service;
import edu.cjlu.loong.model.RestaurantState;
import edu.cjlu.loong.persistence.RestaurantRepository;
import java.io.IOException;
import java.util.Objects;
import java.util.function.UnaryOperator;
/** Owns one committed snapshot shared by all services; saves before publishing a change. */
public final class RepositoryStateStore implements StateStore {
    private final RestaurantRepository repository;
    private RestaurantState state;
    public RepositoryStateStore(RestaurantRepository repository) throws IOException {
        this.repository = Objects.requireNonNull(repository);
        state = Objects.requireNonNull(repository.load());
    }
    @Override public RestaurantState snapshot() { return state; }
    @Override public void update(UnaryOperator<RestaurantState> change) throws IOException {
        RestaurantState candidate = Objects.requireNonNull(change.apply(state));
        repository.save(candidate);
        state = candidate;
    }
}
