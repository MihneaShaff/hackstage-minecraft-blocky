package ro.nibiru.events.api.brand;

import java.util.Collection;
import java.util.Optional;

public interface BrandService {

    Collection<Brand> all();

    Optional<Brand> get(String brandId);

    void register(Brand brand);
}
