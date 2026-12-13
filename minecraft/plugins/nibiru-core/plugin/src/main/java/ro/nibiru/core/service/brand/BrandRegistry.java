package ro.nibiru.core.service.brand;

import ro.nibiru.core.api.Ids;
import ro.nibiru.core.api.brand.Brand;
import ro.nibiru.core.api.brand.BrandService;
import ro.nibiru.core.service.YamlIO;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Brands persisted to {@code brands.yml}:
 * <pre>
 * brands:
 *   nibiru:
 *     name: NEBUNIRU
 *     color: '#FF4FD8'
 *     logo: "\uE000"     # optional font glyph from the resource pack
 * </pre>
 */
public final class BrandRegistry implements BrandService {

    static final String HEADER = "# NibiruCore brands, shared by all modules. Edit here or with /nebuniru brand.\n"
            + "# color: #RRGGBB ; logo: optional resource-pack font glyph (e.g. \"\\uE000\").\n";

    private final Path file;
    private final Logger log;
    private final TreeMap<String, Brand> brands = new TreeMap<>();

    public BrandRegistry(Path file, Logger log) {
        this.file = file;
        this.log = log;
    }

    public synchronized void load() {
        try {
            List<String> errors = new ArrayList<>();
            List<Brand> loaded = decode(YamlIO.read(file), errors);
            brands.clear();
            loaded.forEach(b -> brands.put(b.id(), b));
            errors.forEach(e -> log.warning("brands.yml: " + e));
        } catch (IOException | RuntimeException e) {
            log.log(Level.SEVERE, "Could not read " + file, e);
        }
    }

    private void save() {
        try {
            YamlIO.write(file, encode(brands.values()), HEADER);
        } catch (IOException e) {
            log.log(Level.SEVERE, "Could not save " + file, e);
        }
    }

    @Override
    public synchronized Optional<Brand> get(String id) {
        return Optional.ofNullable(id == null ? null : brands.get(id));
    }

    @Override
    public synchronized List<Brand> list() {
        return List.copyOf(brands.values());
    }

    @Override
    public synchronized Brand save(Brand brand) {
        brands.put(brand.id(), brand);
        save();
        return brand;
    }

    @Override
    public synchronized boolean delete(String id) {
        if (brands.remove(id) == null) return false;
        save();
        return true;
    }

    // --- codec ---

    static Map<String, Object> encode(Iterable<Brand> list) {
        Map<String, Object> brands = new LinkedHashMap<>();
        for (Brand b : list) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", b.name());
            m.put("color", b.color());
            if (b.logo() != null) m.put("logo", b.logo());
            brands.put(b.id(), m);
        }
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("brands", brands);
        return root;
    }

    static List<Brand> decode(Map<String, Object> root, List<String> errors) {
        List<Brand> out = new ArrayList<>();
        YamlIO.map(root.get("brands")).forEach((id, value) -> {
            Map<String, Object> m = YamlIO.map(value);
            try {
                Object logo = m.get("logo");
                out.add(new Brand(Ids.require(id, "brand"), YamlIO.str(m.get("name"), id), YamlIO.str(m.get("color"), null),
                        logo == null ? null : String.valueOf(logo)));
            } catch (IllegalArgumentException e) {
                errors.add("skipped brand '" + id + "': " + e.getMessage());
            }
        });
        return out;
    }
}
