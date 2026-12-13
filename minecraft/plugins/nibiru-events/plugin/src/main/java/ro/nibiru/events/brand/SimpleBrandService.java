package ro.nibiru.events.brand;

import java.io.File;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Logger;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import ro.nibiru.events.api.brand.Brand;
import ro.nibiru.events.api.brand.BrandService;

/** Brandurile, citite din {@code brands.yml}. */
public final class SimpleBrandService implements BrandService {

    private final Map<String, Brand> brands = new LinkedHashMap<>();
    private final Logger logger;

    public SimpleBrandService(Logger logger) {
        this.logger = logger;
    }

    public void load(File file) {
        brands.clear();
        ConfigurationSection root = YamlConfiguration.loadConfiguration(file).getConfigurationSection("brands");
        if (root == null) {
            return;
        }
        for (String id : root.getKeys(false)) {
            ConfigurationSection section = root.getConfigurationSection(id);
            if (section == null) {
                continue;
            }
            register(new Brand(
                    id,
                    section.getString("name", id),
                    section.getString("color", "#ffffff"),
                    Optional.ofNullable(section.getString("logo-glyph"))
            ));
        }
        logger.info("Branduri incarcate: " + brands.size());
    }

    @Override
    public Collection<Brand> all() {
        return Collections.unmodifiableCollection(brands.values());
    }

    @Override
    public Optional<Brand> get(String brandId) {
        return Optional.ofNullable(brands.get(brandId));
    }

    @Override
    public void register(Brand brand) {
        brands.put(brand.id(), brand);
    }
}
