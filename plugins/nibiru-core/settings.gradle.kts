rootProject.name = "NibiruCore"

// api    = ro.nibiru.core.api: interfaces, records and Bukkit events that modules compile against (compileOnly).
// plugin = the NibiruCore plugin itself; its jar bundles the api classes, so the server only needs one jar.
include("api", "plugin")
