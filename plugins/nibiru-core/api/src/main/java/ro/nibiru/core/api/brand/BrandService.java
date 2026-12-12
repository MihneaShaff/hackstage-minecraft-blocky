package ro.nibiru.core.api.brand;

import java.util.List;
import java.util.Optional;

/** Brand registry ({@code plugins/NibiruCore/brands.yml}, editable with {@code /nebuniru brand}). Main thread only. */
public interface BrandService {

    Optional<Brand> get(String id);

    /** All brands, sorted by id. */
    List<Brand> list();

    /** Creates or replaces a brand and saves. */
    Brand save(Brand brand);

    /** Deletes and saves. False if there was no such brand. */
    boolean delete(String id);
}
