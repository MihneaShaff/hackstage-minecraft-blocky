# Arena A VIP lounges

![Entrance, ramp and viewing deck from the block plan](img/vip/decks.png)

The west lounge covers X -88 to -76 and the east lounge X 42 to 54. Both run from Z 84 to 106. Approach from Z 83 at Y 80. The lounges flank the crowd and face south towards the main stage.

## Opening

Follow the [venue installation steps](CENTRAL-STAGE.md). Empty the old bar barrels first. Run `/ne vip build` and check `/ne vip status`. Grant guests `nibiru.events.vip` through the server permission manager. It defaults to false. Players without access return to the entrance with a wristband reminder. Creative and spectator bypass the check.

## Guest walkthrough

- Pass the steward and use the four-wide stairs or the three-wide ramp. Each ramp step rises half a block. Walk straight up without jumping.
- At Y 84, follow the glass to the drink rail. The canopy shades the counter and high tables. Festoon lanterns mark the way to the front seats. The lower lounge has two sofas.
- Right-click a free seat and sneak to stand. Each deck has 17 places including stools, a sofa and two tiers of seats upstairs.
- Right-click the bartender at the counter (X -85 or 45, Z 96). Left-click honey lemonade, mint lemonade or water for a free non-alcoholic item. A full inventory gives a reminder. No points or payment are involved.

Test each entrance, an occupied seat and a full inventory before opening. Move guests out before `/ne vip restore`. This restores both original platforms.

The preview shows the west block plan from opposite sides, with the roof removed in the second view. It simplifies block shapes and omits display models. To regenerate, compile `tools/VipPreview.java` with `VenuePlan.java` and `Cable.java` using `javac -d build`, then run `java -cp build ro.nibiru.events.venue.VipPreview` from the repository root.
