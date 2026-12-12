/**
 * NibiruCore API v1: the shared services every NIBIRU module builds on.
 *
 * <p>Get the API with {@link ro.nibiru.core.api.Nibiru#api()} (or the Bukkit {@code ServicesManager}), then register a
 * {@link ro.nibiru.core.api.module.NibiruModule} through {@link ro.nibiru.core.api.NibiruCoreApi#modules()}.
 * Everything here is an interface, record, enum or Bukkit event: modules compile against it with {@code compileOnly};
 * the NibiruCore plugin jar ships the classes at runtime. See {@code docs/CORE-API.md}.
 */
package ro.nibiru.core.api;
