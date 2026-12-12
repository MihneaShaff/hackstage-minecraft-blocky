# NEBUNIRU coast and dawn

## Sky installation

Copy [the whole datapack](../datapacks/nibiru-resort/) into the world's datapacks directory. This includes the overworld dimension type from the vanilla 26.4 server with warm ambient light, peach fog, violet sky and rose clouds. Check for conflicting dimension overrides when upgrading. The resort biome colours the shallows turquoise. The vanilla day timeline still supplies the eastern sunrise and full daylight at tick 160.

Install the [sky models](../models/sky/README.md) under BetterModel/models and the updated NibiruCore jar. Merge these values into existing NibiruCore/config.yml before restarting (existing files keep their old noon setting).

```yaml
locked-time: 160
sky:
  enabled: true
  range: 176
  speed: 1.0
```

Keep gamerules.advance_time false. Start the server, run `/nebuniru pack build` and distribute the new merged pack as usual. The four independent flights use BetterModel dummy trackers. Each ship moves every tick, checks viewers every half second and closes when nobody is in range. No chunks are kept loaded. Set BetterModel max-sight at least as high as sky.range if overriding its view distance default. Range is in blocks (32–320) and speed scales the core wall clock (0.1–3). `/nebuniru reload` applies changes. Set sky.enabled false before removing models. Without BetterModel the service stays off.
